package com.ua.boardgames.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Тіло POST /api/reviews/{id}/replies. */
public record ReplyRequest(
        @NotBlank(message = "автор обов'язковий") String author,
        @NotBlank(message = "текст відповіді обов'язковий") String text) {
}
