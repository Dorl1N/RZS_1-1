package com.ua.boardgames.web.dto;

import java.util.List;

/**
 * Єдиний формат тіла помилки для всього API.
 *
 * Повертає {@code GlobalExceptionHandler}. Клієнт завжди отримує однаковий JSON, хай би
 * що сталося: гру не знайдено, тіло не пройшло валідацію чи JSON зламаний.
 *
 * @param status  HTTP-код (404, 400…)
 * @param error   назва статусу ("Not Found", "Bad Request")
 * @param message людське пояснення
 * @param details перелік конкретних проблем, наприклад поля, що не пройшли валідацію;
 *                порожній, якщо деталей немає
 */
public record ErrorResponse(int status, String error, String message, List<String> details) {

    public ErrorResponse(int status, String error, String message) {
        this(status, error, message, List.of());
    }
}
