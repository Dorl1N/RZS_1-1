package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;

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

    Optional<BoardGame> findById(Long id);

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
}
