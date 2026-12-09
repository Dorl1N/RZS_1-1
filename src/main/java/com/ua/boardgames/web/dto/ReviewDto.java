package com.ua.boardgames.web.dto;

import java.time.Instant;
import java.util.List;

/** Відгук у відповіді API. Назовні віддаємо DTO, а не документ {@code Review}. */
public record ReviewDto(String id, Long gameId, String author, int rating, String text,
                        Integer playersCount, List<String> tags, Instant createdAt,
                        List<ReplyDto> replies) {
}
