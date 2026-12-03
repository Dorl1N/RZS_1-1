package com.ua.boardgames.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Доменна модель — настільна гра в каталозі магазину.
 *
 * ШАР: domain. З 2.3 це JPA-сутність, яка зберігається в таблиці {@code board_games}.
 * Контракт (поля, гетери/сетери, конструктори) не змінився, тому сервіс, маппер і
 * контролер працюють із нею так само, як із in-memory версією.
 *
 * Імена колонок Spring Boot виводить сам: camelCase → snake_case
 * (minPlayers → min_players, coverUrl → cover_url). Таблицю створює міграція
 * 001-create-board-games.yaml, а Hibernate (ddl-auto=validate) лише звіряє її з цим класом.
 *
 * З 2.5 видавець — окрема сутність {@link Publisher} (міграція 005), а не рядок.
 */
@Entity
@Table(name = "board_games")
public class BoardGame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id генерує БД (IDENTITY-колонка)
    private Long id;

    @Column(nullable = false)
    private String title;

    /**
     * Зв'язок «багато ігор → один видавець» через зовнішній ключ publisher_id.
     *
     * LAZY: при завантаженні гри Hibernate не читає таблицю publishers, а кладе в це поле
     * проксі (заглушку з одним лише id). Рядок видавця читається окремим SELECT, коли код
     * уперше звернеться до його даних (getPublisher().getName()). Для переліку з N ігор
     * це і є проблема N+1. Її прибирає {@code @EntityGraph(attributePaths = "publisher")}
     * у {@code BoardGameJpaRepository}: видавця підтягує той самий запит через JOIN.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publisher_id")
    private Publisher publisher;

    private String genre;          // жанр (для фільтра: Стратегія, Сімейна, Вечірня…)

    @Column(nullable = false)
    private BigDecimal price;

    private Integer minPlayers;
    private Integer maxPlayers;
    private Integer playTimeMinutes;
    private Integer minAge;
    private String coverUrl;       // обкладинка (для картки)

    @Column(length = 2000)
    private String description;    // опис (для сторінки гри)

    /** JPA вимагає конструктор без аргументів. */
    public BoardGame() {
    }

    public BoardGame(Long id, String title, Publisher publisher, String genre, BigDecimal price,
                     Integer minPlayers, Integer maxPlayers, Integer playTimeMinutes,
                     Integer minAge, String coverUrl, String description) {
        this.id = id;
        this.title = title;
        this.publisher = publisher;
        this.genre = genre;
        this.price = price;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        this.playTimeMinutes = playTimeMinutes;
        this.minAge = minAge;
        this.coverUrl = coverUrl;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Publisher getPublisher() {
        return publisher;
    }

    public void setPublisher(Publisher publisher) {
        this.publisher = publisher;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getMinPlayers() {
        return minPlayers;
    }

    public void setMinPlayers(Integer minPlayers) {
        this.minPlayers = minPlayers;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public Integer getPlayTimeMinutes() {
        return playTimeMinutes;
    }

    public void setPlayTimeMinutes(Integer playTimeMinutes) {
        this.playTimeMinutes = playTimeMinutes;
    }

    public Integer getMinAge() {
        return minAge;
    }

    public void setMinAge(Integer minAge) {
        this.minAge = minAge;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
