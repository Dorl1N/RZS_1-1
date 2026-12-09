package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.domain.Publisher;
import com.ua.boardgames.repository.BoardGameRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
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
    private final PublisherJpaRepository publishers;

    public JpaBoardGameRepositoryAdapter(BoardGameJpaRepository jpa, PublisherJpaRepository publishers) {
        this.jpa = jpa;
        this.publishers = publishers;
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
    public Page<BoardGame> findPage(String genre, Integer players, Pageable pageable) {
        return jpa.findPage(genre, players, pageable);
    }

    @Override
    public List<BoardGame> search(String query) {
        return jpa.searchFullText(query);
    }

    @Override
    public List<QuickGameRow> findQuickGames() {
        return jpa.findQuickGamesView().stream()
                .map(JpaBoardGameRepositoryAdapter::toQuickGameRow)
                .toList();
    }

    /** Object[] {id, title, genre, play_time_minutes, price} → типізований рядок. */
    private static QuickGameRow toQuickGameRow(Object[] row) {
        return new QuickGameRow(
                ((Number) row[0]).longValue(),
                (String) row[1],
                (String) row[2],
                ((Number) row[3]).intValue(),
                (BigDecimal) row[4]);
    }

    @Override
    public long countByGenreFunction(String genre) {
        return jpa.countByGenreFunction(genre);
    }

    @Override
    public Optional<BoardGame> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public BoardGame save(BoardGame game) {
        game.setPublisher(resolvePublisher(game.getPublisher()));
        // id == null → INSERT (persist); id задано → UPDATE (merge)
        return jpa.save(game);
    }

    /**
     * Видавець приходить із маппера як новий об'єкт лише з назвою. Шукаємо наявного за назвою,
     * а якщо такого немає — створюємо. Без цього Hibernate відмовився б зберігати гру, що
     * посилається на ще не збережений Publisher (TransientPropertyValueException).
     */
    private Publisher resolvePublisher(Publisher publisher) {
        if (publisher == null || publisher.getId() != null) {
            return publisher;
        }
        return publishers.findByName(publisher.getName())
                .orElseGet(() -> publishers.save(new Publisher(publisher.getName())));
    }

    @Override
    public boolean existsById(Long id) {
        return jpa.existsById(id);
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
