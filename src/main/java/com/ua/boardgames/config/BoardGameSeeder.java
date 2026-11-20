package com.ua.boardgames.config;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.repository.BoardGameRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Наповнює сховище стартовими іграми під час запуску застосунку.
 * Поки немає POST-ендпоінта, нові ігри додаються саме тут.
 */
@Component
public class BoardGameSeeder implements ApplicationRunner {

    private final BoardGameRepository repository;

    public BoardGameSeeder(BoardGameRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        repository.save(new BoardGame(null, "Каркасон", "Hans im Glück",
                new BigDecimal("1150.00"), 2, 5, 35, 7, "/covers/carcassonne.jpg",
                "Гравці по черзі викладають тайли й будують середньовічні міста, дороги та монастирі."));

        repository.save(new BoardGame(null, "Колонізатори", "KOSMOS",
                new BigDecimal("1690.00"), 3, 4, 90, 10, "/covers/catan.jpg",
                "Освоюйте острів, добувайте ресурси, торгуйте із сусідами та будуйте поселення."));

        repository.save(new BoardGame(null, "Діксіт", "Libellud",
                new BigDecimal("1290.00"), 3, 8, 30, 8, "/covers/dixit.jpg",
                "Асоціативна гра з казковими ілюстраціями: вгадайте карту за підказкою оповідача."));

        repository.save(new BoardGame(null, "Кодові імена", "Czech Games Edition",
                new BigDecimal("690.00"), 2, 8, 15, 14, "/covers/codenames.jpg",
                "Командна гра на слова: капітани дають підказки, щоб агенти знайшли своїх шпигунів."));

        repository.save(new BoardGame(null, "Квиток на потяг: Європа", "Days of Wonder",
                new BigDecimal("1990.00"), 2, 5, 60, 8, "/covers/ticket-to-ride-europe.jpg",
                "Збирайте карти вагонів і прокладайте залізничні маршрути між містами Європи."));
    }
}
