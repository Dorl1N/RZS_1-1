package com.ua.boardgames.service;

import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import com.ua.boardgames.web.dto.GenreCountDto;
import com.ua.boardgames.web.dto.PageDto;
import com.ua.boardgames.web.dto.QuickGameDto;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Бізнес-операції над каталогом ігор. Контролер залежить від цього інтерфейсу.
 */
public interface BoardGameService {

    /**
     * @param genre жанр для фільтра; null або порожній рядок — усі ігри
     */
    List<BoardGameCardDto> findAll(String genre);

    /**
     * Одна сторінка карток із метаданими.
     *
     * @param genre    жанр (без урахування регістру); null або порожній — без фільтра
     * @param players  кількість гравців; null — без фільтра
     * @param pageable номер/розмір сторінки й сортування (з ?page=&size=&sort=)
     */
    PageDto<BoardGameCardDto> findPage(String genre, Integer players, Pageable pageable);

    /**
     * Повнотекстовий пошук ігор за словами (назва, жанр, опис), найрелевантніші першими.
     *
     * @param q слова для пошуку; порожній або з самих пробілів запит дає порожній список
     */
    List<BoardGameCardDto> search(String q);

    /** Ігри до 30 хвилин — із SQL-view quick_games. */
    List<QuickGameDto> findQuickGames();

    /** Кількість ігор жанру — зі збереженої функції count_games_by_genre. */
    GenreCountDto countByGenre(String genre);

    BoardGameDetailDto findById(Long id);

    BoardGameDetailDto create(BoardGameRequest request);

    BoardGameDetailDto update(Long id, BoardGameRequest request);

    void delete(Long id);
}
