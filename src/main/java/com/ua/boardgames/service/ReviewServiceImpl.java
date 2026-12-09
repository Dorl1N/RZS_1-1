package com.ua.boardgames.service;

import com.ua.boardgames.domain.Review;
import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.exception.ReviewNotFoundException;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.repository.mongo.ReviewRepository;
import com.ua.boardgames.service.mapper.ReviewMapper;
import com.ua.boardgames.web.dto.ReplyRequest;
import com.ua.boardgames.web.dto.ReviewDto;
import com.ua.boardgames.web.dto.ReviewRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Сервіс відгуків. Працює з двома сховищами:
 *  - {@link BoardGameRepository} (PostgreSQL), лише щоб дізнатися, чи існує гра;
 *  - {@link ReviewRepository} (MongoDB), де лежать самі відгуки.
 *
 * Зовнішнього ключа між ними немає, тому узгодженість забезпечує цей клас:
 * перед додаванням (і читанням переліку) перевіряє, що гра є, інакше 404.
 *
 * Без {@code @Transactional}: Mongo тут без транзакцій (одиночний документ змінюється
 * атомарно), а менеджер транзакцій JPA до Mongo не стосується.
 */
@Service
@Profile("!inmemory")
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviews;
    private final BoardGameRepository games;
    private final ReviewMapper mapper;
    private final Clock clock;

    public ReviewServiceImpl(ReviewRepository reviews, BoardGameRepository games,
                             ReviewMapper mapper, Clock clock) {
        this.reviews = reviews;
        this.games = games;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public ReviewDto add(Long gameId, ReviewRequest request) {
        requireGame(gameId);
        Review saved = reviews.save(mapper.toDocument(gameId, request, now()));
        return mapper.toDto(saved);
    }

    @Override
    public List<ReviewDto> findByGame(Long gameId) {
        requireGame(gameId);
        return reviews.findByGameIdOrderByCreatedAtDescIdDesc(gameId).stream()
                .map(mapper::toDto).toList();
    }

    @Override
    public ReviewDto findById(String reviewId) {
        return mapper.toDto(getExisting(reviewId));
    }

    @Override
    public void delete(String reviewId) {
        if (!reviews.existsById(reviewId)) {
            throw new ReviewNotFoundException(reviewId);
        }
        reviews.deleteById(reviewId);
    }

    @Override
    public ReviewDto addReply(String reviewId, ReplyRequest request) {
        if (!reviews.pushReply(reviewId, mapper.toReply(request, now()))) {
            throw new ReviewNotFoundException(reviewId);
        }
        return findById(reviewId);
    }

    @Override
    public List<ReviewDto> findByReplyAuthor(String author) {
        if (author == null || author.isBlank()) {
            return List.of();
        }
        return reviews.findByRepliesAuthor(author.trim()).stream().map(mapper::toDto).toList();
    }

    @Override
    public void deleteByGame(Long gameId) {
        reviews.deleteByGameId(gameId);
    }

    /**
     * Поточний час з точністю до мілісекунди: саме таку точність має дата в MongoDB (BSON Date).
     * Без обрізання POST повертав би наносекунди, а наступний GET той самий час уже без них.
     */
    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }

    private void requireGame(Long gameId) {
        if (!games.existsById(gameId)) {
            throw new BoardGameNotFoundException(gameId);
        }
    }

    private Review getExisting(String reviewId) {
        return reviews.findById(reviewId).orElseThrow(() -> new ReviewNotFoundException(reviewId));
    }
}
