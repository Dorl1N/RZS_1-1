package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.NullValueInNestedPathException;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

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
    public Page<BoardGame> findPage(String genre, Integer players, Pageable pageable) {
        // ті самі умови, що й у JPQL-запиті JPA-реалізації
        List<BoardGame> matching = storage.values().stream()
                .filter(g -> genre == null || genre.equalsIgnoreCase(g.getGenre()))
                .filter(g -> players == null || fitsPlayers(g, players))
                .sorted(comparatorFor(pageable.getSort()))
                .toList();
        // вирізаємо потрібну сторінку; загальна кількість потрібна для totalElements/totalPages
        int from = (int) Math.min(pageable.getOffset(), matching.size());
        int to = Math.min(from + pageable.getPageSize(), matching.size());
        return new PageImpl<>(matching.subList(from, to), pageable, matching.size());
    }

    private static boolean fitsPlayers(BoardGame g, int players) {
        return g.getMinPlayers() != null && g.getMaxPlayers() != null
                && g.getMinPlayers() <= players && players <= g.getMaxPlayers();
    }

    /** Sort → Comparator: значення поля читаємо за назвою властивості (як ?sort=price,desc). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Comparator<BoardGame> comparatorFor(Sort sort) {
        Comparator<BoardGame> result = null;
        for (Sort.Order order : sort) {
            Comparator<BoardGame> byProperty = Comparator.comparing(
                    g -> (Comparable) propertyValue(g, order.getProperty()),
                    Comparator.nullsLast(Comparator.naturalOrder()));
            if (order.isDescending()) {
                byProperty = byProperty.reversed();
            }
            result = result == null ? byProperty : result.thenComparing(byProperty);
        }
        return result == null ? BY_ID : result.thenComparing(BY_ID);
    }

    /** Значення властивості за шляхом (price, publisher.name); null, якщо по дорозі null. */
    private static Object propertyValue(BoardGame g, String path) {
        try {
            return new BeanWrapperImpl(g).getPropertyValue(path);
        } catch (NullValueInNestedPathException e) {
            return null;   // гра без видавця: publisher == null → publisher.name теж null
        }
    }

    @Override
    public List<BoardGame> search(String query) {
        // у пам'яті tsvector немає — відтворюємо ту саму поведінку: цілі слова, усі слова
        // запиту обов'язкові, вага поля як у ts_rank за замовчуванням (A=1.0, B=0.4, C=0.2)
        Set<String> words = words(query);
        if (words.isEmpty()) {
            return List.of();
        }
        Map<BoardGame, Double> scores = new HashMap<>();
        for (BoardGame g : storage.values()) {
            Set<String> title = words(g.getTitle());
            Set<String> genre = words(g.getGenre());
            Set<String> description = words(g.getDescription());
            double score = 0;
            boolean allFound = true;
            for (String w : words) {
                double weight = title.contains(w) ? 1.0 : genre.contains(w) ? 0.4 : description.contains(w) ? 0.2 : 0;
                if (weight == 0) {
                    allFound = false;
                    break;
                }
                score += weight;
            }
            if (allFound) {
                scores.put(g, score);
            }
        }
        return scores.entrySet().stream()
                .sorted(Map.Entry.<BoardGame, Double>comparingByValue().reversed()
                        .thenComparing(e -> e.getKey().getId()))
                .map(Map.Entry::getKey)
                .toList();
    }

    /** Текст → множина слів у нижньому регістрі (як конфігурація 'simple' у PostgreSQL). */
    private static Set<String> words(String text) {
        if (text == null) {
            return Set.of();
        }
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(w -> !w.isEmpty())
                .collect(Collectors.toSet());
    }

    @Override
    public List<QuickGameRow> findQuickGames() {
        // у пам'яті VIEW немає — відтворюємо його умову: партія до 30 хвилин
        return storage.values().stream()
                .filter(g -> g.getPlayTimeMinutes() != null && g.getPlayTimeMinutes() <= 30)
                .sorted(Comparator.comparing(BoardGame::getPlayTimeMinutes).thenComparing(BoardGame::getTitle))
                .map(g -> new QuickGameRow(g.getId(), g.getTitle(), g.getGenre(),
                        g.getPlayTimeMinutes(), g.getPrice()))
                .toList();
    }

    @Override
    public long countByGenreFunction(String genre) {
        // у пам'яті збереженої функції немає — рахуємо тут
        return storage.values().stream()
                .filter(g -> genre.equalsIgnoreCase(g.getGenre()))
                .count();
    }

    @Override
    public Optional<BoardGame> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return storage.containsKey(id);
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
