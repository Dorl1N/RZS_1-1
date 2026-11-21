package com.ua.boardgames.service;

import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;

import java.util.List;

/**
 * Бізнес-операції над каталогом ігор. Контролер залежить від цього інтерфейсу.
 */
public interface BoardGameService {

    /**
     * @param genre жанр для фільтра; null або порожній рядок — усі ігри
     */
    List<BoardGameCardDto> findAll(String genre);

    BoardGameDetailDto findById(Long id);

    BoardGameDetailDto create(BoardGameRequest request);

    BoardGameDetailDto update(Long id, BoardGameRequest request);

    void delete(Long id);
}
