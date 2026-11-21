package com.ua.boardgames.web.dto;

import java.math.BigDecimal;

/**
 * Вхідний DTO для створення / оновлення гри (тіло POST і PUT).
 *
 * Без id: його призначає сервер (POST) або бере зі шляху (PUT).
 */
public record BoardGameRequest(String title, String publisher, String genre, BigDecimal price,
                               Integer minPlayers, Integer maxPlayers, Integer playTimeMinutes,
                               Integer minAge, String coverUrl, String description) {
}
