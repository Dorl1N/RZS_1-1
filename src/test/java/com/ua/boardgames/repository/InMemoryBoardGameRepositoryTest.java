package com.ua.boardgames.repository;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.domain.Publisher;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UNIT-тест in-memory реалізації: вона має поводитися як JPA-версія (профіль inmemory).
 */
class InMemoryBoardGameRepositoryTest {

    private final InMemoryBoardGameRepository repository = new InMemoryBoardGameRepository();

    private void givenGame(String title, String genre, String price, int minPlayers, int maxPlayers, int minutes) {
        repository.save(new BoardGame(null, title, new Publisher("Видавець"), genre, new BigDecimal(price),
                minPlayers, maxPlayers, minutes, 8, "/covers/test.jpg", "Опис"));
    }

    @Test
    void findPage_slicesAndCountsTotals() {
        for (int i = 1; i <= 25; i++) {
            givenGame("Гра " + i, "Сімейна", "100.00", 2, 4, 40);
        }

        Page<BoardGame> page = repository.findPage(null, null, PageRequest.of(2, 10, Sort.by("id")));

        assertThat(page.getContent()).hasSize(5);
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void findPage_sortsAndFilters() {
        givenGame("Дешева", "Вечірня", "290.00", 2, 10, 30);
        givenGame("Дорога", "Вечірня", "1290.00", 3, 8, 30);
        givenGame("Стратегія", "Стратегія", "2590.00", 2, 4, 90);

        Page<BoardGame> page = repository.findPage("вечірня", 2,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(BoardGame::getTitle).containsExactly("Дешева");

        Page<BoardGame> allByPrice = repository.findPage(null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));
        assertThat(allByPrice.getContent()).extracting(BoardGame::getTitle)
                .containsExactly("Стратегія", "Дорога", "Дешева");
    }

    @Test
    void findPage_sortsByPublisherName_withGameWithoutPublisherLast() {
        repository.save(new BoardGame(null, "Б-гра", new Publisher("Ялинка"), "Сімейна", new BigDecimal("100.00"),
                2, 4, 30, 8, null, "Опис"));
        repository.save(new BoardGame(null, "Без видавця", null, "Сімейна", new BigDecimal("100.00"),
                2, 4, 30, 8, null, "Опис"));
        repository.save(new BoardGame(null, "А-гра", new Publisher("Абрикос"), "Сімейна", new BigDecimal("100.00"),
                2, 4, 30, 8, null, "Опис"));

        assertThat(repository.findPage(null, null, PageRequest.of(0, 10, Sort.by("publisher.name"))).getContent())
                .extracting(BoardGame::getTitle)
                .containsExactly("А-гра", "Б-гра", "Без видавця");
    }

    @Test
    void search_matchesWholeWords_allWordsRequired_titleRanksFirst() {
        repository.save(new BoardGame(null, "Колонізатори", new Publisher("KOSMOS"), "Стратегія", new BigDecimal("1690.00"),
                3, 4, 90, 10, null, "Схоже на Каркасон, але з ресурсами."));
        repository.save(new BoardGame(null, "Каркасон", new Publisher("Hans im Glück"), "Сімейна", new BigDecimal("1150.00"),
                2, 5, 35, 7, null, "Класична гра з тайлами."));

        assertThat(repository.search("каркасон")).extracting(BoardGame::getTitle)
                .containsExactly("Каркасон", "Колонізатори");
        assertThat(repository.search("Карк")).isEmpty();
        assertThat(repository.search("каркасон ресурсами")).extracting(BoardGame::getTitle)
                .containsExactly("Колонізатори");
    }

    @Test
    void quickGamesAndCountMatchViewAndFunction() {
        givenGame("Довга", "Стратегія", "2490.00", 1, 5, 120);
        givenGame("Швидка", "Вечірня", "690.00", 2, 8, 15);

        assertThat(repository.findQuickGames()).extracting(BoardGameRepository.QuickGameRow::title)
                .containsExactly("Швидка");
        assertThat(repository.countByGenreFunction("стратегія")).isEqualTo(1);
    }
}
