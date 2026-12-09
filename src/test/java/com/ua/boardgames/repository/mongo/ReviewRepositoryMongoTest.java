package com.ua.boardgames.repository.mongo;

import com.ua.boardgames.domain.Reply;
import com.ua.boardgames.domain.Review;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Тест Mongo-шару на рівні репозиторію: {@code @DataMongoTest} піднімає лише Spring Data
 * MongoDB (без вебу й без PostgreSQL), а Mongo це справжній контейнер.
 * {@code @ServiceConnection} сам підставляє його адресу в контекст.
 *
 * Автономність: {@code @BeforeEach} чистить колекцію, кожен тест сам створює свої відгуки
 * й перевіряє лише їх.
 */
@DataMongoTest(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers
class ReviewRepositoryMongoTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    @Autowired
    private ReviewRepository repository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Review review(long gameId, String author, int rating, String createdAt) {
        return new Review(gameId, author, rating, "Текст від " + author, 4,
                List.of("кооперативна"), Instant.parse(createdAt));
    }

    @Test
    void save_assignsObjectIdAndRoundTripsAllFields() {
        Review saved = repository.save(new Review(7L, "Олена", 5, "Чудова гра", 3,
                List.of("з дітьми", "швидка"), Instant.parse("2026-01-01T10:00:00Z")));

        assertThat(saved.getId()).isNotBlank();   // Mongo (драйвер) створив ObjectId
        Review found = repository.findById(saved.getId()).orElseThrow();
        assertThat(found.getGameId()).isEqualTo(7L);
        assertThat(found.getAuthor()).isEqualTo("Олена");
        assertThat(found.getRating()).isEqualTo(5);
        assertThat(found.getPlayersCount()).isEqualTo(3);
        assertThat(found.getTags()).containsExactly("з дітьми", "швидка");
        assertThat(found.getCreatedAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"));
        assertThat(found.getReplies()).isEmpty();
    }

    @Test
    void document_isStoredWithUnderscoreIdAndNoSchema() {
        Review saved = repository.save(review(7L, "Олена", 5, "2026-01-01T10:00:00Z"));

        // читаємо «сирий» BSON-документ, повз мапінг: як він лежить у колекції
        Document raw = mongoTemplate.getCollection("reviews").find().first();

        assertThat(raw).isNotNull();
        assertThat(raw.get("_id").toString()).isEqualTo(saved.getId());
        assertThat(raw.get("gameId")).isEqualTo(7L);
        assertThat(raw.get("tags")).isEqualTo(List.of("кооперативна"));
    }

    @Test
    void save_allowsMissingOptionalFields() {
        // гнучка структура: playersCount і tags можуть бути відсутні, жодної міграції не треба
        Review saved = repository.save(new Review(7L, "Іван", 3, "Нормально", null, null,
                Instant.parse("2026-01-01T10:00:00Z")));

        Review found = repository.findById(saved.getId()).orElseThrow();
        assertThat(found.getPlayersCount()).isNull();
        assertThat(found.getTags()).isEmpty();
    }

    @Test
    void findByGameId_returnsOnlyThatGame_newestFirst() {
        repository.save(review(7L, "Старий", 4, "2026-01-01T10:00:00Z"));
        repository.save(review(7L, "Найновіший", 5, "2026-03-01T10:00:00Z"));
        repository.save(review(7L, "Середній", 3, "2026-02-01T10:00:00Z"));
        repository.save(review(8L, "Чужа гра", 1, "2026-04-01T10:00:00Z"));

        List<Review> found = repository.findByGameIdOrderByCreatedAtDescIdDesc(7L);

        assertThat(found).extracting(Review::getAuthor)
                .containsExactly("Найновіший", "Середній", "Старий");
    }

    @Test
    void findByGameId_sameTimestamp_laterInsertedFirst() {
        repository.save(review(7L, "Перший", 4, "2026-01-01T10:00:00Z"));
        repository.save(review(7L, "Другий", 4, "2026-01-01T10:00:00Z"));

        assertThat(repository.findByGameIdOrderByCreatedAtDescIdDesc(7L))
                .extracting(Review::getAuthor).containsExactly("Другий", "Перший");
    }

    @Test
    void findByGameId_unknownGame_isEmpty() {
        repository.save(review(7L, "Олена", 5, "2026-01-01T10:00:00Z"));

        assertThat(repository.findByGameIdOrderByCreatedAtDescIdDesc(999L)).isEmpty();
    }

    @Test
    void nestedReplies_areStoredInsideTheSameDocument() {
        Review saved = repository.save(review(7L, "Олена", 5, "2026-01-01T10:00:00Z"));

        repository.pushReply(saved.getId(), new Reply("Петро", "Згоден", Instant.parse("2026-01-02T10:00:00Z")));
        repository.pushReply(saved.getId(), new Reply("Марія", "А я ні", Instant.parse("2026-01-03T10:00:00Z")));

        Review found = repository.findById(saved.getId()).orElseThrow();
        assertThat(found.getReplies()).extracting(Reply::author).containsExactly("Петро", "Марія");
        assertThat(mongoTemplate.getCollection("reviews").countDocuments()).isEqualTo(1);   // одна колекція, один документ
    }

    @Test
    void pushReply_toMissingReview_returnsFalse() {
        assertThat(repository.pushReply("65f1c0ffee0000000000dead",
                new Reply("Петро", "Привіт", Instant.now()))).isFalse();
        assertThat(repository.pushReply("не-objectid",
                new Reply("Петро", "Привіт", Instant.now()))).isFalse();
    }

    @Test
    void findByRepliesAuthor_queriesByNestedField() {
        Review first = repository.save(review(7L, "Олена", 5, "2026-01-01T10:00:00Z"));
        Review second = repository.save(review(7L, "Іван", 4, "2026-01-02T10:00:00Z"));
        repository.save(review(7L, "Без відповідей", 3, "2026-01-03T10:00:00Z"));
        repository.pushReply(first.getId(), new Reply("Петро", "Згоден", Instant.now()));
        repository.pushReply(second.getId(), new Reply("Марія", "Ні", Instant.now()));

        List<Review> found = repository.findByRepliesAuthor("Петро");

        assertThat(found).extracting(Review::getAuthor).containsExactly("Олена");
        assertThat(repository.findByRepliesAuthor("Ніхто")).isEmpty();
    }

    @Test
    void deleteByGameId_removesOnlyThatGame() {
        repository.save(review(7L, "А", 5, "2026-01-01T10:00:00Z"));
        repository.save(review(7L, "Б", 4, "2026-01-02T10:00:00Z"));
        repository.save(review(8L, "В", 3, "2026-01-03T10:00:00Z"));

        long deleted = repository.deleteByGameId(7L);

        assertThat(deleted).isEqualTo(2);
        assertThat(repository.findAll()).extracting(Review::getAuthor).containsExactly("В");
    }

    @Test
    void deleteById_removesDocument() {
        Review saved = repository.save(review(7L, "Олена", 5, "2026-01-01T10:00:00Z"));

        repository.deleteById(saved.getId());

        assertThat(repository.findById(saved.getId())).isEmpty();
        assertThat(repository.existsById(saved.getId())).isFalse();
    }

    @Test
    void gameIdIndex_isCreatedFromIndexedAnnotation() {
        repository.save(review(7L, "Олена", 5, "2026-01-01T10:00:00Z"));   // колекція з'являється при першому записі

        List<String> indexNames = mongoTemplate.indexOps(Review.class).getIndexInfo().stream()
                .map(i -> i.getName()).toList();

        assertThat(indexNames).contains("gameId");
    }
}
