package com.ua.boardgames.web.dto;

import java.math.BigDecimal;

/**
 * «Швидка» гра (партія до 30 хвилин) — рядок SQL-view quick_games.
 */
public record QuickGameDto(Long id, String title, String genre, Integer playTimeMinutes,
                           BigDecimal price) {
}
