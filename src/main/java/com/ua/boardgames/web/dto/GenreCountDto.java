package com.ua.boardgames.web.dto;

/**
 * Кількість ігор жанру — результат збереженої функції count_games_by_genre.
 */
public record GenreCountDto(String genre, long count) {
}
