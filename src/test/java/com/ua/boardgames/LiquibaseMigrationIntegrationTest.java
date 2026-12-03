package com.ua.boardgames;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Перевіряє роботу Liquibase: під час старту контексту міграції застосовано до чистої БД
 * у контейнері, а кожен changeSet записано в службову таблицю DATABASECHANGELOG.
 *
 * Запити йдуть напряму в БД через {@link JdbcTemplate}: предмет перевірки — результат
 * міграцій, а не HTTP API.
 */
@SpringBootTest
class LiquibaseMigrationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void changelogTable_recordsAppliedChangeSets() {
        List<String> applied = jdbc.queryForList(
                "SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class);

        assertThat(applied).containsExactly(
                "001-create-board-games",
                "002-seed-board-games",
                "003-create-quick-games-view",
                "003-create-count-games-by-genre-function",
                "004-fts-search-vector",
                "005-publishers");
    }

    @Test
    void publishersMigration_replacesTextColumnWithForeignKey() {
        List<String> publisherColumns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_name = 'board_games' AND column_name LIKE 'publisher%'",
                String.class);
        Integer foreignKeys = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.table_constraints "
                        + "WHERE table_name = 'board_games' AND constraint_name = 'fk_board_games_publisher' "
                        + "AND constraint_type = 'FOREIGN KEY'",
                Integer.class);
        // seed-видавці на місці: таблицю publishers тести не чистять (лише ігри)
        Integer seededPublishers = jdbc.queryForObject(
                "SELECT count(*) FROM publishers WHERE name IN ('KOSMOS', 'Libellud', 'Hans im Glück')",
                Integer.class);

        assertThat(publisherColumns).containsExactly("publisher_id");   // старої колонки publisher немає
        assertThat(foreignKeys).isEqualTo(1);
        assertThat(seededPublishers).isEqualTo(3);
    }

    @Test
    void ftsMigration_addsVectorColumnGinIndexAndTrigger() {
        String columnType = jdbc.queryForObject(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_name = 'board_games' AND column_name = 'search_vector'",
                String.class);
        String indexDef = jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE indexname = 'idx_board_games_search_vector'",
                String.class);
        Integer triggers = jdbc.queryForObject(
                "SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_board_games_search_vector'",
                Integer.class);

        assertThat(columnType).isEqualTo("tsvector");
        assertThat(indexDef).contains("USING gin (search_vector)");
        assertThat(triggers).isEqualTo(1);
    }

    @Test
    void migrationCreatesViewAndFunction() {
        Integer views = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.views "
                        + "WHERE table_schema = 'public' AND table_name = 'quick_games'",
                Integer.class);
        Integer functions = jdbc.queryForObject(
                "SELECT count(*) FROM pg_proc WHERE proname = 'count_games_by_genre'",
                Integer.class);

        assertThat(views).isEqualTo(1);
        assertThat(functions).isEqualTo(1);
    }

    @Test
    void migrationCreatesBoardGamesTable() {
        Integer tables = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables "
                        + "WHERE table_schema = 'public' AND table_name = 'board_games'",
                Integer.class);

        assertThat(tables).isEqualTo(1);
    }

    @Test
    void identityCounter_startsAfterSeededIds() {
        // Інші тести чистять board_games (deleteAll), тому рядки seed тут не рахуємо.
        // Натомість перевіряємо, що RESTART WITH 26 спрацював: нова гра не отримає id із 1..25.
        Long nextId = jdbc.queryForObject(
                "INSERT INTO board_games (title, price) VALUES ('Перевірка id', 1) RETURNING id",
                Long.class);
        jdbc.update("DELETE FROM board_games WHERE id = ?", nextId);

        assertThat(nextId).isGreaterThan(25L);
    }
}
