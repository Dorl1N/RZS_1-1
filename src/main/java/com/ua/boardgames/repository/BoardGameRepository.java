package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;

import java.util.List;
import java.util.Optional;

/**
 * Контракт сховища ігор.
 *
 * ШАР: repository. Сервіс залежить від цього інтерфейсу, а не від реалізації (DIP),
 * тож пізніше in-memory сховище можна замінити на БД без змін у сервісі.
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
     * Видалити всі ігри. Потрібно end-to-end тестам: кожен тест стартує з порожнього
     * сховища й сам створює свої дані.
     */
    void deleteAll();
}
