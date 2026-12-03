package com.ua.boardgames.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Вхідний DTO для створення / оновлення гри (тіло POST і PUT).
 *
 * Без id: його призначає сервер (POST) або бере зі шляху (PUT).
 *
 * Анотації Bean Validation описують правила для вхідних даних. Перевірка спрацьовує, коли
 * контролер приймає параметр з {@code @Valid}. Якщо хоч одне правило порушено, Spring
 * відповідає {@code 400 Bad Request} і сервіс не викликається.
 */
public record BoardGameRequest(
        @NotBlank(message = "назва обов'язкова")
        String title,

        @NotBlank(message = "видавець обов'язковий")
        String publisher,

        @NotBlank(message = "жанр обов'язковий")
        String genre,

        @NotNull(message = "ціна обов'язкова")
        @Positive(message = "ціна має бути більшою за 0")
        BigDecimal price,

        @NotNull(message = "мінімальна кількість гравців обов'язкова")
        @Positive(message = "мінімум гравців має бути більшим за 0")
        Integer minPlayers,

        @NotNull(message = "максимальна кількість гравців обов'язкова")
        @Positive(message = "максимум гравців має бути більшим за 0")
        Integer maxPlayers,

        @Positive(message = "тривалість партії має бути більшою за 0")
        Integer playTimeMinutes,          // необов'язкове, але якщо вказане — додатне

        @PositiveOrZero(message = "вік не може бути від'ємним")
        Integer minAge,                   // необов'язкове

        String coverUrl,
        String description
) {

    /**
     * Правило між двома полями: максимум гравців не менший за мінімум.
     * Якщо одне з полів не задане, тут не перевіряємо — про це вже скаже {@code @NotNull}.
     * {@code @JsonIgnore}: це правило, а не поле JSON.
     */
    @JsonIgnore
    @AssertTrue(message = "maxPlayers має бути не меншим за minPlayers")
    public boolean isPlayersRangeValid() {
        return minPlayers == null || maxPlayers == null || maxPlayers >= minPlayers;
    }
}
