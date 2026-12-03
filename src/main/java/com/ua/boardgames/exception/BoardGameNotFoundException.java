package com.ua.boardgames.exception;

/**
 * Гру з таким id не знайдено.
 *
 * {@code @ResponseStatus} тут більше немає (він був до 1.5). Тепер цей виняток перехоплює
 * {@code GlobalExceptionHandler} і повертає 404 зі структурованим тілом {@code ErrorResponse}.
 */
public class BoardGameNotFoundException extends RuntimeException {

    public BoardGameNotFoundException(Long id) {
        super("Гру з id=" + id + " не знайдено");
    }
}
