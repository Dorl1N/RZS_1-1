package com.ua.boardgames.event;

/** Гру видалено з PostgreSQL. Її відгуки в MongoDB більше нікому не потрібні. */
public record BoardGameDeletedEvent(Long gameId) {
}
