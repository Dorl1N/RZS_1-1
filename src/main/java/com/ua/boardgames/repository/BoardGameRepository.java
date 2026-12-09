package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Контракт сховища ігор (порт).
 *
 * ШАР: repository. Сервіс залежить від цього інтерфейсу, а не від реалізації (DIP).
 * Реалізації:
 *  - {@link com.ua.boardgames.repository.jpa.JpaBoardGameRepositoryAdapter} — PostgreSQL (основна);
 *  - {@link InMemoryBoardGameRepository} — пам'ять, лише під профілем {@code inmemory}.
 */
public interface BoardGameRepository {

    List<BoardGame> findAll();

    List<BoardGame> findByGenre(String genre);

    /**
     * Одна сторінка ігор з опційними фільтрами (null = фільтр не застосовується).
     *
     * @param genre    жанр без урахування регістру
     * @param players  кількість гравців: лишаються ігри, де minPlayers ≤ players ≤ maxPlayers
     * @param pageable номер і розмір сторінки + сортування
     * @return сторінка з метаданими (загальна кількість записів і сторінок)
     */
    Page<BoardGame> findPage(String genre, Integer players, Pageable pageable);

    /**
     * Повнотекстовий пошук за словами в назві, жанрі й описі.
     * Гра має містити ВСІ слова запиту (цілими словами, без урахування регістру).
     * Результат відсортовано за релевантністю: збіг у назві важить більше, ніж у жанрі,
     * а збіг у жанрі — більше, ніж в описі.
     */
    List<BoardGame> search(String query);

    /** Рядки SQL-view quick_games — ігри, партія в які триває до 30 хвилин. */
    List<QuickGameRow> findQuickGames();

    /** Кількість ігор жанру, порахована збереженою функцією count_games_by_genre у БД. */
    long countByGenreFunction(String genre);

    Optional<BoardGame> findById(Long id);

    /** Чи є гра з таким id. Дешевше за findById: сутність не вантажиться. */
    boolean existsById(Long id);

    BoardGame save(BoardGame game);

    /**
     * @return true, якщо гру було видалено; false, якщо такої не було
     */
    boolean deleteById(Long id);

    /**
     * Видалити всі ігри. Потрібно інтеграційним тестам: кожен тест стартує з порожнього
     * сховища й сам створює свої дані.
     */
    void deleteAll();

    /** Рядок view quick_games — лише ті колонки, які view повертає. */
    record QuickGameRow(Long id, String title, String genre, Integer playTimeMinutes, BigDecimal price) {
    }
}
