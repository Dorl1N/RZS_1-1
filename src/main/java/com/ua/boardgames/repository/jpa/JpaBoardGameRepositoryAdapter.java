package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.repository.BoardGameRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Реалізація доменного {@link BoardGameRepository} поверх Spring Data JPA (PostgreSQL).
 *
 * ШАР: repository/jpa. Це адаптер: він реалізує НАШ інтерфейс сховища й делегує виклики
 * в {@link BoardGameJpaRepository}. Сервіс і контролер залежать від того самого
 * {@code BoardGameRepository}, що й у Модулі 1, тому перехід із пам'яті на БД їх не зачепив.
 *
 * {@code @Primary} — основна реалізація інтерфейсу. {@code @Profile("!inmemory")} — під профілем
 * inmemory цього біна немає зовсім: там немає БД, і працює {@code InMemoryBoardGameRepository}.
 */
@Repository
@Primary
@Profile("!inmemory")
public class JpaBoardGameRepositoryAdapter implements BoardGameRepository {

    private final BoardGameJpaRepository jpa;

    public JpaBoardGameRepositoryAdapter(BoardGameJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<BoardGame> findAll() {
        // як і в in-memory версії — стабільний порядок за id
        return jpa.findAll(Sort.by("id"));
    }

    @Override
    public List<BoardGame> findByGenre(String genre) {
        return jpa.findByGenreIgnoreCaseOrderById(genre);
    }

    @Override
    public Optional<BoardGame> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public BoardGame save(BoardGame game) {
        // id == null → INSERT (persist); id задано → UPDATE (merge)
        return jpa.save(game);
    }

    @Override
    public boolean deleteById(Long id) {
        if (!jpa.existsById(id)) {
            return false;
        }
        jpa.deleteById(id);
        return true;
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();   // один DELETE замість SELECT + DELETE для кожного рядка
    }
}
