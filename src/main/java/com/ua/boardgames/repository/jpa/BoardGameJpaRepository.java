package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Spring Data JPA репозиторій для {@link BoardGame}.
 *
 * ШАР: repository/jpa. Реалізацію інтерфейсу генерує Spring Data: від {@link JpaRepository}
 * успадковано findAll, findById, save, existsById, deleteById, deleteAll тощо.
 *
 * Це НЕ доменний контракт {@code BoardGameRepository} — з ним цей інтерфейс поєднує
 * адаптер {@link JpaBoardGameRepositoryAdapter}.
 */
public interface BoardGameJpaRepository extends JpaRepository<BoardGame, Long> {

    /**
     * Похідний запит (derived query): Spring Data будує SQL з назви методу —
     * WHERE UPPER(genre) = UPPER(?) ORDER BY id.
     */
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
     */
    @Query(value = """
            SELECT g FROM BoardGame g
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
     * Повнотекстовий пошук (FTS) по стовпцю search_vector (міграція 004).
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
     */
    @Query(value = """
            SELECT * FROM board_games
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<BoardGame> searchFullText(@Param("q") String q);

    /** Виклик збереженої функції count_games_by_genre(text) — повертає одне число. */
    @Query(value = "SELECT count_games_by_genre(:genre)", nativeQuery = true)
    long countByGenreFunction(@Param("genre") String genre);
}
