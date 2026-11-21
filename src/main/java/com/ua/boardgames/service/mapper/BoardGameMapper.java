package com.ua.boardgames.service.mapper;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.springframework.stereotype.Component;

/**
 * Перетворення між доменним {@link BoardGame} і DTO для API.
 */
@Component
public class BoardGameMapper {

    public BoardGameCardDto toCard(BoardGame g) {
        return new BoardGameCardDto(g.getId(), g.getTitle(), g.getPublisher(),
                g.getPrice(), g.getCoverUrl());
    }

    public BoardGameDetailDto toDetail(BoardGame g) {
        return new BoardGameDetailDto(g.getId(), g.getTitle(), g.getPublisher(), g.getGenre(),
                g.getPrice(), g.getMinPlayers(), g.getMaxPlayers(), g.getPlayTimeMinutes(),
                g.getMinAge(), g.getCoverUrl(), g.getDescription());
    }

    public BoardGame toDomain(BoardGameRequest r) {
        BoardGame g = new BoardGame();
        g.setTitle(r.title());
        g.setPublisher(r.publisher());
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
