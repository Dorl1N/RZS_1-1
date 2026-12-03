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
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BoardGameServiceImpl implements BoardGameService {

    private final BoardGameRepository repository;
    private final BoardGameMapper mapper;

    public BoardGameServiceImpl(BoardGameRepository repository, BoardGameMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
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
        return mapper.toCardPage(repository.findPage(genreFilter, players, pageable));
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
    public BoardGameDetailDto create(BoardGameRequest request) {
        BoardGame game = mapper.toDomain(request);
        game.setId(null);   // id призначає сховище
        return mapper.toDetail(repository.save(game));
    }

    @Override
    public BoardGameDetailDto update(Long id, BoardGameRequest request) {
        getExisting(id);    // 404, якщо гри немає
        BoardGame game = mapper.toDomain(request);
        game.setId(id);
        return mapper.toDetail(repository.save(game));
    }

    @Override
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new BoardGameNotFoundException(id);
        }
    }

    private BoardGame getExisting(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BoardGameNotFoundException(id));
    }
}
