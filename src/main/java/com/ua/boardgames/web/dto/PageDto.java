package com.ua.boardgames.web.dto;

import java.util.List;

/**
 * Сторінка результатів у відповіді API.
 *
 * Власний вузький контракт замість Spring-типу {@code Page<T>}: у {@code Page} багато
 * службових полів (pageable, sort, first, last, numberOfElements…), які стали б частиною API.
 * Клієнту для навігації достатньо цього:
 *
 * @param content       елементи поточної сторінки
 * @param page          номер сторінки (з 0)
 * @param size          розмір сторінки
 * @param totalElements скільки записів за умовами фільтра на всіх сторінках разом
 * @param totalPages    скільки всього сторінок
 */
public record PageDto<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
