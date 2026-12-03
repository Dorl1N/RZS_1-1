package com.ua.boardgames.repository;

import com.ua.boardgames.AbstractIntegrationTest;
import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.domain.Publisher;
import com.ua.boardgames.repository.BoardGameRepository.QuickGameRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Інтеграційний тест шару репозиторію проти справжнього PostgreSQL (Testcontainers).
 *
 * Бін {@link BoardGameRepository} тут — реальний JPA-адаптер, нічого не замокано.
 * Перевіряємо пагінацію, сортування, фільтри, SQL-view і збережену функцію.
 * Автономність: {@code @BeforeEach} чистить таблицю, кожен тест сам створює свої ігри.
 */
@SpringBootTest
class BoardGameRepositoryIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private BoardGameRepository repository;

    @BeforeEach
    void clearDatabase() {
        repository.deleteAll();
    }

    private BoardGame givenGame(String title, String genre, String price,
                                int minPlayers, int maxPlayers, int minutes) {
        return repository.save(new BoardGame(null, title, new Publisher("Видавець"), genre, new BigDecimal(price),
                minPlayers, maxPlayers, minutes, 8, "/covers/test.jpg", "Опис"));
    }

    private void givenGames(int count) {
        for (int i = 1; i <= count; i++) {
            givenGame("Гра " + i, "Сімейна", String.valueOf(100 + i * 10), 2, 4, 30 + i);
        }
    }

    @Test
    void findPage_returnsRequestedSliceWithTotals() {
        givenGames(25);

        Page<BoardGame> first = repository.findPage(null, null, PageRequest.of(0, 10, Sort.by("id")));
        Page<BoardGame> last = repository.findPage(null, null, PageRequest.of(2, 10, Sort.by("id")));

        assertThat(first.getContent()).hasSize(10);
        assertThat(first.getTotalElements()).isEqualTo(25);
        assertThat(first.getTotalPages()).isEqualTo(3);
        assertThat(first.getNumber()).isZero();
        assertThat(last.getContent()).hasSize(5);   // 25 = 10 + 10 + 5
        assertThat(last.getContent().get(0).getTitle()).isEqualTo("Гра 21");
    }

    @Test
    void findPage_sortsByPriceDescending() {
        givenGame("Дешева", "Вечірня", "290.00", 2, 10, 30);
        givenGame("Дорога", "Стратегія", "2590.00", 2, 4, 90);
        givenGame("Середня", "Сімейна", "1150.00", 2, 5, 35);

        Page<BoardGame> page = repository.findPage(null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(BoardGame::getTitle)
                .containsExactly("Дорога", "Середня", "Дешева");
    }

    @Test
    void findPage_sortsByTwoFields() {
        givenGame("Б", "Вечірня", "500.00", 2, 4, 30);
        givenGame("А", "Вечірня", "500.00", 2, 4, 30);
        givenGame("В", "Вечірня", "100.00", 2, 4, 30);

        Page<BoardGame> page = repository.findPage(null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Order.desc("price"), Sort.Order.asc("title"))));

        assertThat(page.getContent()).extracting(BoardGame::getTitle).containsExactly("А", "Б", "В");
    }

    @Test
    void findPage_filtersByGenreIgnoringCase_beforePaging() {
        givenGame("Діксіт", "Вечірня", "1290.00", 3, 8, 30);
        givenGame("Уно", "Вечірня", "290.00", 2, 10, 30);
        givenGame("Колонізатори", "Стратегія", "1690.00", 3, 4, 90);

        Page<BoardGame> page = repository.findPage("ВЕЧІРНЯ", null, PageRequest.of(0, 1, Sort.by("id")));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getTotalElements()).isEqualTo(2);   // рахується за фільтром, а не всі 3
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    void findPage_filtersByPlayerCount() {
        givenGame("Для двох", "Для двох", "790.00", 2, 2, 30);
        givenGame("Від трьох", "Вечірня", "1290.00", 3, 8, 30);
        givenGame("Два-чотири", "Сімейна", "1450.00", 2, 4, 45);

        Page<BoardGame> forTwo = repository.findPage(null, 2, PageRequest.of(0, 10, Sort.by("id")));
        Page<BoardGame> forSix = repository.findPage(null, 6, PageRequest.of(0, 10, Sort.by("id")));

        assertThat(forTwo.getContent()).extracting(BoardGame::getTitle)
                .containsExactly("Для двох", "Два-чотири");
        assertThat(forSix.getContent()).extracting(BoardGame::getTitle).containsExactly("Від трьох");
    }

    @Test
    void findPage_combinesGenreAndPlayers() {
        givenGame("Діксіт", "Вечірня", "1290.00", 3, 8, 30);
        givenGame("Кодові імена", "Вечірня", "690.00", 2, 8, 15);
        givenGame("Каркасон", "Сімейна", "1150.00", 2, 5, 35);

        Page<BoardGame> page = repository.findPage("Вечірня", 2, PageRequest.of(0, 10, Sort.by("id")));

        assertThat(page.getContent()).extracting(BoardGame::getTitle).containsExactly("Кодові імена");
    }

    @Test
    void findQuickGames_readsViewWithGamesUpTo30Minutes() {
        givenGame("Довга", "Стратегія", "2490.00", 1, 5, 120);
        givenGame("Тридцять", "Вечірня", "1290.00", 3, 8, 30);
        givenGame("П'ятнадцять", "Вечірня", "690.00", 2, 8, 15);

        List<QuickGameRow> rows = repository.findQuickGames();

        // view фільтрує play_time_minutes <= 30, запит сортує за часом
        assertThat(rows).extracting(QuickGameRow::title).containsExactly("П'ятнадцять", "Тридцять");
        assertThat(rows.get(0).playTimeMinutes()).isEqualTo(15);
        assertThat(rows.get(0).price()).isEqualByComparingTo("690.00");
    }

    @Test
    void countByGenreFunction_countsInDatabaseIgnoringCase() {
        givenGame("Діксіт", "Вечірня", "1290.00", 3, 8, 30);
        givenGame("Уно", "Вечірня", "290.00", 2, 10, 30);
        givenGame("Колонізатори", "Стратегія", "1690.00", 3, 4, 90);

        assertThat(repository.countByGenreFunction("вечірня")).isEqualTo(2);
        assertThat(repository.countByGenreFunction("Кооперативна")).isZero();
    }
}
