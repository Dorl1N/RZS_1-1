package com.ua.boardgames.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.boardgames.AbstractIntegrationTest;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.repository.mongo.ReviewRepository;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end тест відгуків: контролер → сервіс → PostgreSQL (гра) + MongoDB (відгуки),
 * обидві БД справжні, у Testcontainers (див. {@link AbstractIntegrationTest}).
 *
 * Автономність: {@code @BeforeEach} чистить і таблицю ігор, і колекцію відгуків; кожен тест сам
 * створює свою гру й свої відгуки через API.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BoardGameRepository games;

    @Autowired
    private ReviewRepository reviews;

    @BeforeEach
    void clean() {
        reviews.deleteAll();
        games.deleteAll();
    }

    /** Створює гру в PostgreSQL через API і повертає її id. */
    private long givenGame(String title) throws Exception {
        BoardGameRequest r = new BoardGameRequest(title, "Видавець", "Сімейна", new BigDecimal("1000.00"),
                2, 4, 30, 8, "/covers/test.jpg", "Опис");
        String body = mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    /** Додає відгук через API і повертає його id (ObjectId рядком). */
    private String givenReview(long gameId, String author, int rating, String text) throws Exception {
        String body = mockMvc.perform(post("/api/games/{id}/reviews", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"%s","rating":%d,"text":"%s","playersCount":3,"tags":["з дітьми"]}
                                """.formatted(author, rating, text)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    /**
     * Повідомлення валідації з винятку, яким Spring відповів 400. Тіло помилки (з полем errors)
     * формує сторінка /error Spring Boot, а MockMvc до неї не доходить, тож перевіряємо виняток.
     * Як виглядає справжнє тіло, показано в requests.md.
     */
    private static List<String> validationMessages(MvcResult result) {
        var ex = (MethodArgumentNotValidException) result.getResolvedException();
        assertThat(ex).isNotNull();
        return ex.getFieldErrors().stream().map(e -> e.getDefaultMessage()).toList();
    }

    @Test
    void addAndList_roundTrip_newestFirst() throws Exception {
        long gameId = givenGame("Азул");
        givenReview(gameId, "Олена", 5, "Дуже гарна");
        givenReview(gameId, "Іван", 4, "Непогано");

        mockMvc.perform(get("/api/games/{id}/reviews", gameId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].author", contains("Іван", "Олена")))   // найновіший перший
                .andExpect(jsonPath("$[0].gameId").value(gameId))
                .andExpect(jsonPath("$[0].tags", contains("з дітьми")))
                .andExpect(jsonPath("$[0].replies", hasSize(0)));
    }

    @Test
    void add_returnsCreatedDocument() throws Exception {
        long gameId = givenGame("Азул");

        mockMvc.perform(post("/api/games/{id}/reviews", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"  Олена ","rating":5,"text":"Гарна","tags":["", " швидка "]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.author").value("Олена"))
                .andExpect(jsonPath("$.playersCount").doesNotExist())
                .andExpect(jsonPath("$.tags", contains("швидка")))
                .andExpect(jsonPath("$.createdAt").isString());
    }

    @Test
    void list_showsOnlyReviewsOfThatGame() throws Exception {
        long azul = givenGame("Азул");
        long catan = givenGame("Катан");
        givenReview(azul, "Олена", 5, "Про Азул");
        givenReview(catan, "Іван", 3, "Про Катан");

        mockMvc.perform(get("/api/games/{id}/reviews", catan))
                .andExpect(jsonPath("$[*].text", contains("Про Катан")));
    }

    @Test
    void add_toMissingGame_returns404_andNothingIsSaved() throws Exception {
        mockMvc.perform(post("/api/games/{id}/reviews", 999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"Олена","rating":5,"text":"Гарна"}
                                """))
                .andExpect(status().isNotFound());

        assertThat(reviews.count()).isZero();
    }

    @Test
    void list_forMissingGame_returns404() throws Exception {
        mockMvc.perform(get("/api/games/{id}/reviews", 999))
                .andExpect(status().isNotFound());
    }

    @Test
    void add_blankText_returns400_andNothingIsSaved() throws Exception {
        long gameId = givenGame("Азул");

        mockMvc.perform(post("/api/games/{id}/reviews", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"Олена","rating":5,"text":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(result -> assertThat(validationMessages(result))
                        .containsExactly("текст відгуку обов'язковий"));

        assertThat(reviews.count()).isZero();
    }

    @Test
    void add_ratingOutOfRange_returns400() throws Exception {
        long gameId = givenGame("Азул");

        mockMvc.perform(post("/api/games/{id}/reviews", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"Олена","rating":6,"text":"Гарна"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(result -> assertThat(validationMessages(result))
                        .containsExactly("оцінка має бути від 1 до 5"));
    }

    @Test
    void getOne_andDelete_thenGone() throws Exception {
        long gameId = givenGame("Азул");
        String reviewId = givenReview(gameId, "Олена", 5, "Гарна");

        mockMvc.perform(get("/api/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("Гарна"));

        mockMvc.perform(delete("/api/reviews/{id}", reviewId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/reviews/{id}", reviewId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/reviews/{id}", reviewId))
                .andExpect(status().isNotFound());
    }

    @Test
    void reply_isNestedInsideReview_andSearchableByAuthor() throws Exception {
        long gameId = givenGame("Азул");
        String reviewId = givenReview(gameId, "Олена", 5, "Гарна");
        givenReview(gameId, "Іван", 4, "Без відповідей");

        mockMvc.perform(post("/api/reviews/{id}/replies", reviewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"Петро","text":"Згоден"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(reviewId))
                .andExpect(jsonPath("$.replies[0].author").value("Петро"))
                .andExpect(jsonPath("$.replies[0].text").value("Згоден"));

        mockMvc.perform(get("/api/reviews").param("replyAuthor", "Петро"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].author", contains("Олена")));
    }

    @Test
    void reply_toMissingReview_returns404() throws Exception {
        mockMvc.perform(post("/api/reviews/{id}/replies", "65f1c0ffee0000000000dead")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"Петро","text":"Згоден"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingGame_removesItsReviewsFromMongo() throws Exception {
        long azul = givenGame("Азул");
        long catan = givenGame("Катан");
        givenReview(azul, "Олена", 5, "Про Азул");
        givenReview(azul, "Іван", 4, "Ще про Азул");
        givenReview(catan, "Марія", 3, "Про Катан");

        mockMvc.perform(delete("/api/games/{id}", azul))
                .andExpect(status().isNoContent());

        // відгуки Азула прибрано після коміту видалення; відгук Катану лишився
        assertThat(reviews.findAll()).extracting(r -> r.getText()).containsExactly("Про Катан");
    }
}
