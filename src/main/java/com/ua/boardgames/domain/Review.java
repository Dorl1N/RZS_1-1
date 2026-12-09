package com.ua.boardgames.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Відгук гравця про настільну гру. Документ колекції {@code reviews} у MongoDB.
 *
 * Сама гра лежить у PostgreSQL, а відгуки в Mongo (polyglot persistence). Зв'язок між ними
 * звичайне поле {@link #gameId}: зовнішнього ключа між різними СУБД не буває, тож існування
 * гри перевіряє застосунок (див. ReviewServiceImpl).
 *
 * Чому саме відгуки в Mongo, а не в Postgres, описано в README.
 */
@Document("reviews")
public class Review {

    /** _id документа: ObjectId, який Mongo показує рядком. */
    @Id
    private String id;

    /** id гри в PostgreSQL. НЕ зовнішній ключ; індекс прискорює вибірку відгуків однієї гри. */
    @Indexed
    private Long gameId;

    private String author;
    private int rating;
    private String text;

    /** Скількох гравців була партія. Необов'язкове: у старих відгуків поля може не бути. */
    private Integer playersCount;

    /** Довільні мітки («кооперативна», «з дітьми»…), у кожного відгуку свій набір. */
    private List<String> tags = new ArrayList<>();

    private Instant createdAt;

    /** Вкладені документи. */
    private List<Reply> replies = new ArrayList<>();

    /**
     * Конструктор, через який Spring Data створює об'єкт при читанні з Mongo (єдиний публічний).
     * id і replies виставляються після нього напряму в поля.
     */
    public Review(Long gameId, String author, int rating, String text, Integer playersCount,
                  List<String> tags, Instant createdAt) {
        this.gameId = gameId;
        this.author = author;
        this.rating = rating;
        this.text = text;
        this.playersCount = playersCount;
        this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public Long getGameId() {
        return gameId;
    }

    public String getAuthor() {
        return author;
    }

    public int getRating() {
        return rating;
    }

    public String getText() {
        return text;
    }

    public Integer getPlayersCount() {
        return playersCount;
    }

    public List<String> getTags() {
        return tags;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Reply> getReplies() {
        return replies;
    }
}
