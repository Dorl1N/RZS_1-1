package com.ua.boardgames.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Відгуку з таким id не знайдено → HTTP 404.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ReviewNotFoundException extends RuntimeException {

    public ReviewNotFoundException(String id) {
        super("Відгук з id=" + id + " не знайдено");
    }
}
