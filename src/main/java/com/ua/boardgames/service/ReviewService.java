package com.ua.boardgames.service;

import com.ua.boardgames.web.dto.ReplyRequest;
import com.ua.boardgames.web.dto.ReviewDto;
import com.ua.boardgames.web.dto.ReviewRequest;

import java.util.List;

/**
 * Відгуки до ігор: документи в MongoDB, гри в PostgreSQL.
 */
public interface ReviewService {

    /**
     * Додати відгук до гри.
     *
     * @throws com.ua.boardgames.exception.BoardGameNotFoundException якщо гри немає в PostgreSQL
     */
    ReviewDto add(Long gameId, ReviewRequest request);

    /**
     * Відгуки гри, найновіші першими.
     *
     * @throws com.ua.boardgames.exception.BoardGameNotFoundException якщо гри немає
     */
    List<ReviewDto> findByGame(Long gameId);

    ReviewDto findById(String reviewId);

    /** @throws com.ua.boardgames.exception.ReviewNotFoundException якщо відгуку немає */
    void delete(String reviewId);

    /** Додати відповідь у вкладений масив {@code replies}; повертає оновлений відгук. */
    ReviewDto addReply(String reviewId, ReplyRequest request);

    /** Відгуки, під якими є відповідь цього автора (запит за вкладеним полем). */
    List<ReviewDto> findByReplyAuthor(String author);

    /** Видалити всі відгуки гри (викликається, коли гру видалено з PostgreSQL). */
    void deleteByGame(Long gameId);
}
