package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.BoardGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Тест ШАРУ РЕПОЗИТОРІЮ на рівні БД: зріз {@code @DataJpaTest} проти справжнього PostgreSQL.
 *
 * <ul>
 *   <li>{@code @DataJpaTest} піднімає лише JPA-частину: сутності, Spring Data репозиторії,
 *       datasource і Liquibase. Сервісів, контролерів і адаптера тут немає, тому тестуємо
 *       сам {@link BoardGameJpaRepository} — його запити.</li>
 *   <li>Типово {@code @DataJpaTest} підмінив би БД вбудованою в пам'яті (H2). Наші запити
 *       специфічні для PostgreSQL (tsvector, @@, ts_rank, тригер), тож підміну вимикаємо:
 *       {@code @AutoConfigureTestDatabase(replace = NONE)}.</li>
 *   <li>{@code @Container} + {@code @ServiceConnection}: Testcontainers запускає postgres:16-alpine,
 *       а Spring Boot сам бере з нього url/логін/пароль. На чистій БД контейнера Liquibase
 *       застосовує всі міграції, зокрема 004 (FTS).</li>
 * </ul>
 *
 * Автономність: кожен тест виконується в транзакції, яку {@code @DataJpaTest} відкочує наприкінці.
 * {@code @BeforeEach} у тій самій транзакції прибирає 25 стартових ігор із seed-міграції, і кожен
 * тест створює рівно ті ігри, які перевіряє. Після відкату seed знову на місці.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class BoardGameJpaRepositoryDataJpaTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private BoardGameJpaRepository repository;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void startFromEmptyTable() {
        repository.deleteAllInBatch();
    }

    /**
     * Зберігає гру й одразу робить flush: INSERT іде в БД, і тригер заповнює search_vector.
     * Без flush нативний пошук міг би не побачити рядок, що досі лише в пам'яті Hibernate.
     */
    private BoardGame givenGame(String title, String genre, String price, int minPlayers, int maxPlayers,
                                String description) {
        return em.persistAndFlush(new BoardGame(null, title, "Видавець", genre, new BigDecimal(price),
                minPlayers, maxPlayers, 30, 8, "/covers/test.jpg", description));
    }

    private BoardGame givenGame(String title, String description) {
        return givenGame(title, "Сімейна", "1000.00", 2, 4, description);
    }

    private static List<String> titles(List<BoardGame> games) {
        return games.stream().map(BoardGame::getTitle).toList();
    }

    // --- пагінація й сортування ---

    @Test
    void findPage_returnsRequestedSizeAndTotals() {
        for (int i = 1; i <= 25; i++) {
            givenGame("Гра " + i, "Опис");
        }

        Page<BoardGame> page = repository.findPage(null, null, PageRequest.of(0, 10, Sort.by("id")));

        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void findPage_secondPageContinuesFirst() {
        for (int i = 1; i <= 15; i++) {
            givenGame("Гра " + i, "Опис");
        }

        Page<BoardGame> second = repository.findPage(null, null, PageRequest.of(1, 10, Sort.by("id")));

        assertThat(second.getNumber()).isEqualTo(1);
        assertThat(titles(second.getContent())).containsExactly("Гра 11", "Гра 12", "Гра 13", "Гра 14", "Гра 15");
    }

    @Test
    void findPage_sortsByPriceDescending() {
        givenGame("Дешева", "Вечірня", "290.00", 2, 10, "Опис");
        givenGame("Дорога", "Стратегія", "2590.00", 2, 4, "Опис");
        givenGame("Середня", "Сімейна", "1150.00", 2, 5, "Опис");

        Page<BoardGame> page = repository.findPage(null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(titles(page.getContent())).containsExactly("Дорога", "Середня", "Дешева");
    }

    // --- фільтри ---

    @Test
    void findPage_filtersByGenreIgnoringCaseAndByPlayers() {
        givenGame("Діксіт", "Вечірня", "1290.00", 3, 8, "Опис");
        givenGame("Кодові імена", "Вечірня", "690.00", 2, 8, "Опис");
        givenGame("Каркасон", "Сімейна", "1150.00", 2, 5, "Опис");

        Page<BoardGame> party = repository.findPage("ВЕЧІРНЯ", null, PageRequest.of(0, 10, Sort.by("id")));
        Page<BoardGame> partyForTwo = repository.findPage("вечірня", 2, PageRequest.of(0, 10, Sort.by("id")));

        assertThat(party.getTotalElements()).isEqualTo(2);
        assertThat(titles(partyForTwo.getContent())).containsExactly("Кодові імена");
    }

    @Test
    void derivedQuery_findsByGenreIgnoringCase() {
        givenGame("Діксіт", "Вечірня", "1290.00", 3, 8, "Опис");
        givenGame("Каркасон", "Сімейна", "1150.00", 2, 5, "Опис");

        assertThat(titles(repository.findByGenreIgnoreCaseOrderById("сімейна"))).containsExactly("Каркасон");
    }

    // --- повнотекстовий пошук ---

    @Test
    void search_findsByWholeWord_notBySubstring() {
        givenGame("Каркасон", "Будуйте міста й дороги з тайлів.");

        assertThat(titles(repository.searchFullText("Каркасон"))).containsExactly("Каркасон");
        assertThat(titles(repository.searchFullText("каркасон"))).containsExactly("Каркасон");  // регістр не важить
        assertThat(repository.searchFullText("Карк")).isEmpty();      // підрядок — не слово
        assertThat(repository.searchFullText("тайл")).isEmpty();      // «тайлів» — інше слово
    }

    @Test
    void search_withSeveralWords_requiresAllOfThem() {
        givenGame("Азул", "Викладайте візерунки з кольорової плитки.");
        givenGame("Кінгдоміно", "Складайте королівство з кольорових тайлів.");
        givenGame("Каркасон", "Викладайте тайли й будуйте міста.");

        assertThat(titles(repository.searchFullText("викладайте"))).containsExactly("Азул", "Каркасон");
        // обидва слова мусять бути в грі: plainto_tsquery ставить між ними «І»
        assertThat(titles(repository.searchFullText("викладайте тайли"))).containsExactly("Каркасон");
    }

    @Test
    void search_ranksTitleMatchAboveDescriptionMatch() {
        // створюємо спершу гру, де слово лише в описі, щоб збіг за id не дав правильний порядок випадково
        givenGame("Колонізатори", "Схоже на Каркасон, але з ресурсами й торгівлею.");
        givenGame("Каркасон", "Класична гра з тайлами.");

        List<BoardGame> found = repository.searchFullText("Каркасон");

        // вага A (назва) більша за C (опис), тож ts_rank ставить «Каркасон» першим
        assertThat(titles(found)).containsExactly("Каркасон", "Колонізатори");
    }

    @Test
    void search_findsByGenreWord() {
        givenGame("Ханабі", "Кооперативна", "390.00", 2, 5, "Феєрверк.");
        givenGame("Уно", "Вечірня", "290.00", 2, 10, "Карти.");

        assertThat(titles(repository.searchFullText("кооперативна"))).containsExactly("Ханабі");
    }

    @Test
    void search_hasNoStemming_withSimpleConfiguration() {
        givenGame("Колонізатори", "Стратегія", "1690.00", 3, 4, "Опис.");

        assertThat(repository.searchFullText("стратегія")).hasSize(1);
        // 'simple' не зводить словоформи до основи: інша форма слова не знаходиться
        assertThat(repository.searchFullText("стратегії")).isEmpty();
    }

    @Test
    void trigger_updatesSearchVectorWhenTitleChanges() {
        BoardGame game = givenGame("Каркасон", "Класична гра з тайлами.");

        game.setTitle("Азул");
        em.flush();   // UPDATE → тригер BEFORE UPDATE перераховує search_vector

        assertThat(titles(repository.searchFullText("Азул"))).containsExactly("Азул");
        assertThat(repository.searchFullText("Каркасон")).isEmpty();
    }

    @Test
    void search_withPunctuationInQuery_doesNotFail() {
        givenGame("Каркасон", "Класична гра.");

        // plainto_tsquery відкидає службові символи; to_tsquery на "Каркасон & | !" впав би
        assertThat(titles(repository.searchFullText("Каркасон & | !"))).containsExactly("Каркасон");
    }
}
