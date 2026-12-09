package com.ua.boardgames.service;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.service.mapper.BoardGameMapper;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import com.ua.boardgames.web.dto.GenreCountDto;
import com.ua.boardgames.web.dto.PageDto;
import com.ua.boardgames.web.dto.QuickGameDto;
import com.ua.boardgames.event.BoardGameDeletedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Транзакції (з 2.5). Видавець гри — LAZY-зв'язок, а open-in-view вимкнено, тож маппер мусить
 * читати видавця, поки сесія Hibernate ще відкрита, тобто всередині методу сервісу. Тому весь
 * сервіс працює в транзакції: readOnly для читання, звичайна для create/update/delete
 * (там і пошук-або-створення видавця, і збереження гри йдуть в одній транзакції).
 * Без цього getPublisher().getName() у маппері кинув би LazyInitializationException.
 *
 * Під профілем inmemory менеджера транзакцій немає, і Spring Boot не вмикає обробку
 * {@code @Transactional}: анотації просто ігноруються.
 */
@Service
@Transactional(readOnly = true)
public class BoardGameServiceImpl implements BoardGameService {

    private final BoardGameRepository repository;
    private final BoardGameMapper mapper;
    private final ApplicationEventPublisher events;

    public BoardGameServiceImpl(BoardGameRepository repository, BoardGameMapper mapper,
                                ApplicationEventPublisher events) {
        this.repository = repository;
        this.mapper = mapper;
        this.events = events;
    }

    @Override
    public List<BoardGameCardDto> findAll(String genre) {
        List<BoardGame> games = (genre == null || genre.isBlank())
                ? repository.findAll()
                : repository.findByGenre(genre);
        return games.stream().map(mapper::toCard).toList();
    }

    @Override
    public PageDto<BoardGameCardDto> findPage(String genre, Integer players, Pageable pageable) {
        String genreFilter = (genre == null || genre.isBlank()) ? null : genre.trim();
        return mapper.toCardPage(repository.findPage(genreFilter, players, sortPublisherByName(pageable)));
    }

    /**
     * У API поле publisher — назва видавця, тож ?sort=publisher має сортувати за назвою.
     * У сутності ж publisher — зв'язок, і сортування за ним дало б порядок за publisher_id.
     * Тому перекладаємо publisher → publisher.name. Інші поля лишаються як є.
     */
    private static Pageable sortPublisherByName(Pageable pageable) {
        if (pageable.isUnpaged() || pageable.getSort().getOrderFor("publisher") == null) {
            return pageable;
        }
        Sort sort = Sort.by(pageable.getSort().stream()
                .map(o -> o.getProperty().equals("publisher") ? o.withProperty("publisher.name") : o)
                .toList());
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    @Override
    public List<BoardGameCardDto> search(String q) {
        if (q == null || q.isBlank()) {
            return List.of();   // нема слів — нема що шукати (і не смикаємо БД)
        }
        return repository.search(q.trim()).stream().map(mapper::toCard).toList();
    }

    @Override
    public List<QuickGameDto> findQuickGames() {
        return repository.findQuickGames().stream().map(mapper::toQuickGame).toList();
    }

    @Override
    public GenreCountDto countByGenre(String genre) {
        return new GenreCountDto(genre, repository.countByGenreFunction(genre));
    }

    @Override
    public BoardGameDetailDto findById(Long id) {
        return mapper.toDetail(getExisting(id));
    }

    @Override
    @Transactional
    public BoardGameDetailDto create(BoardGameRequest request) {
        BoardGame game = mapper.toDomain(request);
        game.setId(null);   // id призначає сховище
        return mapper.toDetail(repository.save(game));
    }

    @Override
    @Transactional
    public BoardGameDetailDto update(Long id, BoardGameRequest request) {
        getExisting(id);    // 404, якщо гри немає
        BoardGame game = mapper.toDomain(request);
        game.setId(id);
        return mapper.toDetail(repository.save(game));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new BoardGameNotFoundException(id);
        }
        // 2.6: відгуки гри лежать у MongoDB. Слухач прибере їх після коміту цієї транзакції.
        events.publishEvent(new BoardGameDeletedEvent(id));
    }

    private BoardGame getExisting(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BoardGameNotFoundException(id));
    }
}
