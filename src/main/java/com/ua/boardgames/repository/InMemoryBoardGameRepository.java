package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Реалізація сховища в пам'яті (ConcurrentHashMap + лічильник id).
 * Дані живуть лише до перезапуску застосунку.
 *
 * З 2.3 основне сховище — PostgreSQL ({@code JpaBoardGameRepositoryAdapter}). Ця реалізація
 * лишилась і вмикається профілем {@code inmemory}: так видно, що для заміни сховища
 * достатньо підставити іншу реалізацію того самого інтерфейсу.
 */
@Repository
@Profile("inmemory")
public class InMemoryBoardGameRepository implements BoardGameRepository {

    private static final Comparator<BoardGame> BY_ID = Comparator.comparing(BoardGame::getId);

    private final Map<Long, BoardGame> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<BoardGame> findAll() {
        return storage.values().stream()
                .sorted(BY_ID)
                .toList();
    }

    @Override
    public List<BoardGame> findByGenre(String genre) {
        return storage.values().stream()
                .filter(g -> genre.equalsIgnoreCase(g.getGenre()))
                .sorted(BY_ID)
                .toList();
    }

    @Override
    public Optional<BoardGame> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public BoardGame save(BoardGame game) {
        if (game.getId() == null) {
            game.setId(sequence.incrementAndGet());
        }
        storage.put(game.getId(), game);
        return game;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
        sequence.set(0);
    }
}
