package com.ua.boardgames.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * Тіло POST /api/games/{id}/reviews. Обов'язкові: автор, оцінка 1–5 і текст.
 * playersCount і tags необов'язкові, це і є «гнучка» частина документа.
 */
public record ReviewRequest(
        @NotBlank(message = "автор обов'язковий") String author,
        @Min(value = 1, message = "оцінка має бути від 1 до 5")
        @Max(value = 5, message = "оцінка має бути від 1 до 5") int rating,
        @NotBlank(message = "текст відгуку обов'язковий") String text,
        @Min(value = 1, message = "гравців має бути щонайменше 1") Integer playersCount,
        List<String> tags) {
}
