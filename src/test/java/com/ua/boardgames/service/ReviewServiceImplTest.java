package com.ua.boardgames.service;

import com.ua.boardgames.domain.Reply;
import com.ua.boardgames.domain.Review;
import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.exception.ReviewNotFoundException;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.repository.mongo.ReviewRepository;
import com.ua.boardgames.service.mapper.ReviewMapper;
import com.ua.boardgames.web.dto.ReplyRequest;
import com.ua.boardgames.web.dto.ReviewDto;
import com.ua.boardgames.web.dto.ReviewRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UNIT-тест сервісу відгуків: обидва репозиторії (Postgres і Mongo) замокано, маппер справжній,
 * годинник фіксований.
 */
class ReviewServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-09T12:00:00.123Z");

    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final BoardGameRepository games = mock(BoardGameRepository.class);
    private final ReviewService service = new ReviewServiceImpl(reviews, games, new ReviewMapper(),
            Clock.fixed(NOW.plusNanos(456_789), ZoneOffset.UTC));   // годинник точніший за мілісекунду

    private final ReviewRequest request = new ReviewRequest(" Олена ", 5, " Гарна ", 3, List.of("швидка"));

    @Test
    void add_checksGameInPostgres_thenSavesToMongoWithCurrentTime() {
        when(games.existsById(7L)).thenReturn(true);
        when(reviews.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReviewDto dto = service.add(7L, request);

        ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
        verify(reviews).save(saved.capture());
        assertThat(saved.getValue().getGameId()).isEqualTo(7L);
        assertThat(saved.getValue().getAuthor()).isEqualTo("Олена");   // пробіли обрізано
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);   // обрізано до мілісекунд, як у Mongo
        assertThat(dto.text()).isEqualTo("Гарна");
    }

    @Test
    void add_toMissingGame_throws404_andDoesNotTouchMongo() {
        when(games.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.add(999L, request))
                .isInstanceOf(BoardGameNotFoundException.class);
        verify(reviews, never()).save(any());
    }

    @Test
    void findByGame_missingGame_throws404() {
        when(games.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.findByGame(999L))
                .isInstanceOf(BoardGameNotFoundException.class);
        verify(reviews, never()).findByGameIdOrderByCreatedAtDescIdDesc(any());
    }

    @Test
    void delete_missingReview_throws404() {
        when(reviews.existsById("x")).thenReturn(false);

        assertThatThrownBy(() -> service.delete("x")).isInstanceOf(ReviewNotFoundException.class);
        verify(reviews, never()).deleteById(anyString());
    }

    @Test
    void addReply_pushesReplyWithCurrentTime() {
        Review review = new Review(7L, "Олена", 5, "Гарна", null, null, NOW);
        when(reviews.pushReply(eq("r1"), any())).thenReturn(true);
        when(reviews.findById("r1")).thenReturn(Optional.of(review));

        service.addReply("r1", new ReplyRequest("Петро", "Згоден"));

        verify(reviews).pushReply("r1", new Reply("Петро", "Згоден", NOW));
    }

    @Test
    void addReply_missingReview_throws404() {
        when(reviews.pushReply(eq("x"), any())).thenReturn(false);

        assertThatThrownBy(() -> service.addReply("x", new ReplyRequest("Петро", "Згоден")))
                .isInstanceOf(ReviewNotFoundException.class);
    }

    @Test
    void findByReplyAuthor_blank_returnsEmptyWithoutQuery() {
        assertThat(service.findByReplyAuthor("  ")).isEmpty();
        verify(reviews, never()).findByRepliesAuthor(any());
    }
}
