package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Spring Data JPA репозиторій для {@link BoardGame}.
 *
 * ШАР: repository/jpa. Реалізацію інтерфейсу генерує Spring Data: від {@link JpaRepository}
 * успадковано findAll, findById, save, existsById, deleteById, deleteAll тощо.
 *
 * Це НЕ доменний контракт {@code BoardGameRepository} — з ним цей інтерфейс поєднує
 * адаптер {@link JpaBoardGameRepositoryAdapter}.
 *
 * <h2>N+1 і {@code @EntityGraph}</h2>
 * {@code BoardGame.publisher} — LAZY {@code @ManyToOne}. Без підказки запит переліку читає лише
 * board_games, а маппер, звертаючись до назви видавця кожної гри, змушує Hibernate робити ще
 * по одному SELECT до publishers на кожного видавця: 1 + N запитів.
 * {@code @EntityGraph(attributePaths = "publisher")} каже: «разом з іграми одразу підтягни
 * поле publisher». Hibernate додає до того самого запиту LEFT JOIN publishers, тож N зникає.
 * "publisher" — це назва ПОЛЯ в класі BoardGame, а не таблиці чи колонки.
 *
 * Граф стоїть на всіх методах, якими користується адаптер. Успадкований від JpaRepository
 * {@code findAll(Pageable)} навмисно лишено без графа: на ньому тест показує, як виглядає N+1.
 */
public interface BoardGameJpaRepository extends JpaRepository<BoardGame, Long> {

    /** Перелік усіх ігор (GET /api/games) — разом із видавцями. */
    @Override
    @EntityGraph(attributePaths = "publisher")
    List<BoardGame> findAll(Sort sort);

    /** Одна гра (GET /api/games/{id}) — одним запитом із JOIN замість двох. */
    @Override
    @EntityGraph(attributePaths = "publisher")
    Optional<BoardGame> findById(Long id);

    /**
     * Похідний запит (derived query): Spring Data будує SQL з назви методу —
     * WHERE UPPER(genre) = UPPER(?) ORDER BY id.
     */
    @EntityGraph(attributePaths = "publisher")
    List<BoardGame> findByGenreIgnoreCaseOrderById(String genre);

    /**
     * Пагінований перелік з опційними фільтрами — JPQL через {@code @Query}.
     *
     * Патерн {@code (:param IS NULL OR ...)}: якщо параметр null, умова завжди істинна й
     * фільтр не застосовується. {@code CAST(:genre AS string)} явно задає тип параметра,
     * щоб PostgreSQL не отримав null невідомого типу всередині LOWER(...).
     *
     * ORDER BY у запиті немає: сортування бере Spring Data з {@link Pageable} (?sort=...)
     * і сам додає його до запиту, а також LIMIT/OFFSET для сторінки.
     * {@code countQuery} рахує загальну кількість за тими самими умовами — з неї
     * {@code Page} знає totalElements і totalPages.
     *
     * {@code @EntityGraph} підтягує видавця тим самим запитом; countQuery лишається простим
     * count без JOIN. Для {@code @ManyToOne} JOIN не множить рядків, тож LIMIT/OFFSET сторінки
     * працюють у БД як і раніше.
     *
     * Навіщо явний {@code LEFT JOIN g.publisher p}, якщо p ніде не вжито: заради ?sort=publisher.name.
     * Без нього Spring Data дописує {@code ORDER BY g.publisher.name}, а такий неявний шлях Hibernate
     * перетворює на INNER JOIN, і ігри без видавця зникають зі сторінки. З явним LEFT JOIN Hibernate
     * бере для сортування (і для @EntityGraph) саме його: у SQL один left join publishers.
     */
    @EntityGraph(attributePaths = "publisher")
    @Query(value = """
            SELECT g FROM BoardGame g LEFT JOIN g.publisher p
            WHERE (:genre IS NULL OR LOWER(g.genre) = LOWER(CAST(:genre AS string)))
              AND (:players IS NULL OR (g.minPlayers <= :players AND g.maxPlayers >= :players))
            """,
            countQuery = """
            SELECT count(g) FROM BoardGame g
            WHERE (:genre IS NULL OR LOWER(g.genre) = LOWER(CAST(:genre AS string)))
              AND (:players IS NULL OR (g.minPlayers <= :players AND g.maxPlayers >= :players))
            """)
    Page<BoardGame> findPage(@Param("genre") String genre,
                             @Param("players") Integer players,
                             Pageable pageable);

    /**
     * Читання SQL-view quick_games нативним запитом (nativeQuery = true — це SQL, не JPQL:
     * view не є сутністю, JPQL про нього не знає). Кожен рядок приходить як Object[]
     * {id, title, genre, play_time_minutes, price}.
     */
    @Query(value = """
            SELECT id, title, genre, play_time_minutes, price
            FROM quick_games
            ORDER BY play_time_minutes, title
            """, nativeQuery = true)
    List<Object[]> findQuickGamesView();

    /**
     * Повнотекстовий пошук (FTS) по стовпцю search_vector (міграція 004): id знайдених ігор
     * у порядку релевантності.
     *
     * Нативний SQL, бо в JPQL немає операторів повнотекстового пошуку PostgreSQL:
     *  - {@code plainto_tsquery('simple', :q)} робить із тексту користувача tsquery: розбиває
     *    на слова, переводить у нижній регістр і ставить між словами «І» (усі мають бути);
     *    розділові знаки й спецсимволи безпечні, на відміну від to_tsquery;
     *  - {@code @@} — чи відповідає документ (tsvector) запиту (tsquery); цей оператор
     *    використовує GIN-індекс;
     *  - {@code ts_rank} — оцінка релевантності з урахуванням ваг A/B/C; за нею сортуємо,
     *    а за однакової оцінки — за id, щоб порядок був стабільним.
     * Шукає цілі слова, а не підрядки: «Карк» не знайде «Каркасон».
     *
     * Повертає лише id: на нативний запит {@code @EntityGraph} не діє, і {@code SELECT *}
     * дав би ігри з LAZY-видавцями, тобто знову N+1. Самі ігри дочитує {@link #searchFullText}.
     */
    @Query(value = """
            SELECT id FROM board_games
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<Long> searchFullTextIds(@Param("q") String q);

    /** Ігри з указаними id разом із видавцями (WHERE id IN (...) + LEFT JOIN publishers). */
    @EntityGraph(attributePaths = "publisher")
    List<BoardGame> findByIdIn(Collection<Long> ids);

    /**
     * Повнотекстовий пошук: ігри разом із видавцями, найрелевантніші першими.
     *
     * Рівно 2 запити за будь-якої кількості знайдених ігор: нативний FTS дає id у порядку
     * ts_rank, а {@link #findByIdIn} дочитує ігри з видавцями. IN (...) порядку не зберігає,
     * тож розставляємо ігри назад у порядку id з першого запиту.
     * (default-метод інтерфейсу Spring Data не перетворює на запит, а просто викликає.)
     */
    default List<BoardGame> searchFullText(String q) {
        List<Long> ids = searchFullTextIds(q);
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, BoardGame> byId = findByIdIn(ids).stream()
                .collect(Collectors.toMap(BoardGame::getId, Function.identity()));
        return ids.stream().map(byId::get).toList();
    }

    /** Виклик збереженої функції count_games_by_genre(text) — повертає одне число. */
    @Query(value = "SELECT count_games_by_genre(:genre)", nativeQuery = true)
    long countByGenreFunction(@Param("genre") String genre);
}
