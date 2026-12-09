package com.ua.boardgames.event;

import com.ua.boardgames.service.ReviewService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Прибирає відгуки видаленої гри. Між PostgreSQL і MongoDB немає ні зовнішнього ключа, ні
 * {@code ON DELETE CASCADE}, тож без цього відгуки лишалися б «сиротами».
 *
 * Слухач спрацьовує ПІСЛЯ коміту транзакції видалення (AFTER_COMMIT). Якщо видалення гри
 * відкотиться, відгуки лишаться на місці. Ціна: якщо застосунок впаде між комітом і чисткою,
 * відгуки-сироти залишаться (див. README, розділ про узгодженість).
 */
@Component
@Profile("!inmemory")
public class ReviewCleanupListener {

    private final ReviewService reviews;

    public ReviewCleanupListener(ReviewService reviews) {
        this.reviews = reviews;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGameDeleted(BoardGameDeletedEvent event) {
        reviews.deleteByGame(event.gameId());
    }
}
