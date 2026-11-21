package com.ua.boardgames.web.dto;

import java.math.BigDecimal;

/**
 * Сторінка гри — повний набір полів.
 */
public record BoardGameDetailDto(Long id, String title, String publisher, String genre,
                                 BigDecimal price, Integer minPlayers, Integer maxPlayers,
                                 Integer playTimeMinutes, Integer minAge,
                                 String coverUrl, String description) {
}
