package com.ua.boardgames.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Видавець настільних ігор — окрема сутність (таблиця publishers, міграція 005).
 *
 * Одна гра має одного видавця, один видавець — багато ігор: з боку гри це
 * {@code @ManyToOne} ({@link BoardGame#getPublisher()}).
 */
@Entity
@Table(name = "publishers")
public class Publisher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    /** JPA вимагає конструктор без аргументів. */
    protected Publisher() {
    }

    public Publisher(String name) {
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
