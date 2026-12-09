package com.ua.boardgames.web;

import com.ua.boardgames.service.ReviewService;
import com.ua.boardgames.web.dto.ReplyRequest;
import com.ua.boardgames.web.dto.ReviewDto;
import com.ua.boardgames.web.dto.ReviewRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Відгуки: під-ресурс гри (документи в MongoDB).
 *
 *   GET    /api/games/{id}/reviews          → відгуки гри, найновіші першими (404, якщо гри немає)
 *   POST   /api/games/{id}/reviews          → додати відгук (201 / 400 / 404)
 *   GET    /api/reviews/{reviewId}          → один відгук (404)
 *   DELETE /api/reviews/{reviewId}          → видалити відгук (204 / 404)
 *   POST   /api/reviews/{reviewId}/replies  → відповідь на відгук, вкладений документ (201 / 400 / 404)
 *   GET    /api/reviews?replyAuthor=…       → відгуки, де є відповідь цього автора
 *
 * Під профілем inmemory (без баз даних) цього контролера немає.
 */
@RestController
@Profile("!inmemory")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/api/games/{gameId}/reviews")
    public List<ReviewDto> listForGame(@PathVariable Long gameId) {
        return reviewService.findByGame(gameId);
    }

    @PostMapping("/api/games/{gameId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto add(@PathVariable Long gameId, @Valid @RequestBody ReviewRequest request) {
        return reviewService.add(gameId, request);
    }

    @GetMapping("/api/reviews/{reviewId}")
    public ReviewDto getOne(@PathVariable String reviewId) {
        return reviewService.findById(reviewId);
    }

    @DeleteMapping("/api/reviews/{reviewId}")
    public ResponseEntity<Void> delete(@PathVariable String reviewId) {
        reviewService.delete(reviewId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/reviews/{reviewId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto reply(@PathVariable String reviewId, @Valid @RequestBody ReplyRequest request) {
        return reviewService.addReply(reviewId, request);
    }

    @GetMapping("/api/reviews")
    public List<ReviewDto> byReplyAuthor(@RequestParam String replyAuthor) {
        return reviewService.findByReplyAuthor(replyAuthor);
    }
}
