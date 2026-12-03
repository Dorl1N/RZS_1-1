package com.ua.boardgames.web;

import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.web.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Глобальна обробка помилок.
 *
 * ШАР: web. {@code @RestControllerAdvice} застосовує ці {@code @ExceptionHandler}-методи до
 * всіх контролерів, тож помилки обробляються в одному місці, а не в кожному контролері.
 * Відповідь завжди має формат {@link ErrorResponse}, а статус задає {@code @ResponseStatus}
 * на методі-обробнику.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Гру не знайдено (GET/PUT/DELETE за неіснуючим id) → 404. */
    @ExceptionHandler(BoardGameNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(BoardGameNotFoundException ex) {
        return new ErrorResponse(HttpStatus.NOT_FOUND.value(), "Not Found", ex.getMessage());
    }

    /**
     * Тіло не пройшло {@code @Valid} → 400 з переліком проблем у форматі "поле: повідомлення".
     * Список відсортовано, щоб відповідь була однаковою від запиту до запиту: Bean Validation
     * не гарантує порядок порушень.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .sorted()
                .toList();
        return new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "Bad Request",
                "Помилка валідації вхідних даних", details);
    }

    /** Тіло не вдалося прочитати: зламаний JSON або значення не того типу ("price": "дорого") → 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleUnreadableBody(HttpMessageNotReadableException ex) {
        return new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "Bad Request",
                "Тіло запиту не є коректним JSON для гри");
    }

    /** Параметр шляху чи запиту не того типу, наприклад /api/games/abc замість числового id → 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "Bad Request",
                "Некоректне значення параметра '" + ex.getName() + "': " + ex.getValue());
    }
}
