package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Реалізація сховища в пам'яті (ConcurrentHashMap + лічильник id).
 */
@Repository
public class InMemoryBoardGameRepository implements BoardGameRepository {

    private final Map<Long, BoardGame> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<BoardGame> findAll() {
        List<BoardGame> games = new ArrayList<>(storage.values());
        games.sort((a, b) -> Long.compare(a.getId(), b.getId()));
        return games;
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
}
