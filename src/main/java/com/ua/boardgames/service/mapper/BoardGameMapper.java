package com.ua.boardgames.service.mapper;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import org.springframework.stereotype.Component;

/**
 * Перетворює доменний {@link BoardGame} на DTO для API.
 */
@Component
public class BoardGameMapper {

    public BoardGameCardDto toCard(BoardGame g) {
        return new BoardGameCardDto(g.getId(), g.getTitle(), g.getPublisher(),
                g.getPrice(), g.getCoverUrl());
    }

    public BoardGameDetailDto toDetail(BoardGame g) {
        return new BoardGameDetailDto(g.getId(), g.getTitle(), g.getPublisher(), g.getPrice(),
                g.getMinPlayers(), g.getMaxPlayers(), g.getPlayTimeMinutes(),
                g.getMinAge(), g.getCoverUrl(), g.getDescription());
    }
}
