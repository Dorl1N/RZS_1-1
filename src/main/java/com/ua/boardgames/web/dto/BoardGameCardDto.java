package com.ua.boardgames.web.dto;

import java.math.BigDecimal;

/**
 * Картка гри для переліку — мінімум полів.
 */
public record BoardGameCardDto(Long id, String title, String publisher,
                               BigDecimal price, String coverUrl) {
}
