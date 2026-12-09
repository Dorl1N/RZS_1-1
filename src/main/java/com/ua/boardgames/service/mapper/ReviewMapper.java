package com.ua.boardgames.service.mapper;

import com.ua.boardgames.domain.Reply;
import com.ua.boardgames.domain.Review;
import com.ua.boardgames.web.dto.ReplyDto;
import com.ua.boardgames.web.dto.ReplyRequest;
import com.ua.boardgames.web.dto.ReviewDto;
import com.ua.boardgames.web.dto.ReviewRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Перетворення між документом {@link Review} і DTO. Час створення задає викликач (сервіс),
 * тож маппер лишається чистою функцією без годинника.
 */
@Component
public class ReviewMapper {

    public Review toDocument(Long gameId, ReviewRequest r, Instant createdAt) {
        return new Review(gameId, r.author().trim(), r.rating(), r.text().trim(),
                r.playersCount(), cleanTags(r.tags()), createdAt);
    }

    public Reply toReply(ReplyRequest r, Instant createdAt) {
        return new Reply(r.author().trim(), r.text().trim(), createdAt);
    }

    public ReviewDto toDto(Review review) {
        return new ReviewDto(review.getId(), review.getGameId(), review.getAuthor(),
                review.getRating(), review.getText(), review.getPlayersCount(),
                List.copyOf(review.getTags()), review.getCreatedAt(),
                review.getReplies().stream().map(this::toReplyDto).toList());
    }

    private ReplyDto toReplyDto(Reply reply) {
        return new ReplyDto(reply.author(), reply.text(), reply.createdAt());
    }

    /** Прибирає порожні мітки й пробіли навколо. */
    private static List<String> cleanTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream().filter(t -> t != null && !t.isBlank()).map(String::trim).toList();
    }
}
