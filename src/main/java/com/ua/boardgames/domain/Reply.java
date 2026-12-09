package com.ua.boardgames.domain;

import java.time.Instant;

/**
 * Відповідь на відгук. Це ВКЛАДЕНИЙ документ: лежить усередині масиву {@code replies} відгуку,
 * без окремої колекції, власного id і JOIN. У реляційній моделі для цього потрібна була б
 * друга таблиця з зовнішнім ключем.
 */
public record Reply(String author, String text, Instant createdAt) {
}
