package com.ua.boardgames.service.mapper;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.domain.Publisher;
import com.ua.boardgames.repository.BoardGameRepository.QuickGameRow;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import com.ua.boardgames.web.dto.PageDto;
import com.ua.boardgames.web.dto.QuickGameDto;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/**
 * Перетворення між доменним {@link BoardGame} і DTO для API.
 *
 * Видавець у API лишився рядком (назвою), як і до 2.5: клієнт не знає, що в БД це окрема
 * таблиця. Маппер читає назву з {@link Publisher}, а з запиту будує новий, ще не збережений
 * Publisher лише з назвою. Знайти наявного видавця або створити нового — справа сховища.
 */
@Component
public class BoardGameMapper {

    public BoardGameCardDto toCard(BoardGame g) {
        return new BoardGameCardDto(g.getId(), g.getTitle(), publisherName(g),
                g.getPrice(), g.getCoverUrl());
    }

    public BoardGameDetailDto toDetail(BoardGame g) {
        return new BoardGameDetailDto(g.getId(), g.getTitle(), publisherName(g), g.getGenre(),
                g.getPrice(), g.getMinPlayers(), g.getMaxPlayers(), g.getPlayTimeMinutes(),
                g.getMinAge(), g.getCoverUrl(), g.getDescription());
    }

    /**
     * Назва видавця або null, якщо його немає.
     * Якщо publisher — ще не завантажений LAZY-проксі, getName() робить SELECT до publishers.
     */
    private static String publisherName(BoardGame g) {
        return g.getPublisher() == null ? null : g.getPublisher().getName();
    }

    /** Spring {@code Page<BoardGame>} → власний {@code PageDto} карток із метаданими сторінки. */
    public PageDto<BoardGameCardDto> toCardPage(Page<BoardGame> page) {
        return new PageDto<>(
                page.getContent().stream().map(this::toCard).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    public QuickGameDto toQuickGame(QuickGameRow row) {
        return new QuickGameDto(row.id(), row.title(), row.genre(), row.playTimeMinutes(), row.price());
    }

    public BoardGame toDomain(BoardGameRequest r) {
        BoardGame g = new BoardGame();
        g.setTitle(r.title());
        g.setPublisher(r.publisher() == null || r.publisher().isBlank()
                ? null
                : new Publisher(r.publisher().trim()));
        g.setGenre(r.genre());
        g.setPrice(r.price());
        g.setMinPlayers(r.minPlayers());
        g.setMaxPlayers(r.maxPlayers());
        g.setPlayTimeMinutes(r.playTimeMinutes());
        g.setMinAge(r.minAge());
        g.setCoverUrl(r.coverUrl());
        g.setDescription(r.description());
        return g;   // id тут не встановлюємо — це робить сервіс
    }
}
