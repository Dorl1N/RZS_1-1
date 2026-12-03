package com.ua.boardgames.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.boardgames.AbstractIntegrationTest;
import com.ua.boardgames.domain.Publisher;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.repository.jpa.PublisherJpaRepository;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end тест: увесь застосунок (контролер → сервіс → JPA-адаптер → PostgreSQL у
 * Testcontainers), нічого не замокано.
 *
 * Автономність: {@code @BeforeEach} очищає таблицю, і кожен тест сам створює потрібні йому
 * ігри через API ({@link #givenGame}). Тести не залежать від seed-даних і один від одного.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BoardGameApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BoardGameRepository repository;

    @Autowired
    private PublisherJpaRepository publishers;

    @BeforeEach
    void clearDatabase() {
        repository.deleteAll();
    }

    private BoardGameRequest request(String title, String genre, String price) {
        return new BoardGameRequest(title, "Видавець", genre, new BigDecimal(price),
                2, 4, 30, 8, "/covers/test.jpg", "Опис");
    }

    /** Створює гру через POST і повертає її id, призначений базою. */
    private long givenGame(String title, String genre, String price) throws Exception {
        String body = mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(title, genre, price))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    /** Створює гру вказаного видавця (null — без видавця). */
    private void givenGameBy(String title, String publisher) throws Exception {
        BoardGameRequest r = new BoardGameRequest(title, publisher, "Сімейна", new BigDecimal("1000.00"),
                2, 4, 30, 8, "/covers/test.jpg", "Опис");
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publisher").value(publisher));
    }

    @Test
    void create_reusesPublisherByName_andSortByPublisherMeansByName() throws Exception {
        givenGameBy("Б-гра", "Ялинка");
        givenGameBy("Без видавця", null);
        givenGameBy("А-гра", "Абрикос");
        givenGameBy("В-гра", "Абрикос");

        // ?sort=publisher → за назвою видавця (сервіс перекладає на publisher.name), далі за id;
        // гра без видавця лишається в переліку й іде в кінець
        mockMvc.perform(get("/api/games/page").param("sort", "publisher").param("sort", "id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[*].title").value(contains("А-гра", "В-гра", "Б-гра", "Без видавця")))
                .andExpect(jsonPath("$.content[*].publisher").value(contains("Абрикос", "Абрикос", "Ялинка", null)));

        // дві гри «Абрикос» посилаються на одного видавця, а не на двох однакових
        assertThat(publishers.findAll()).extracting(Publisher::getName).containsOnlyOnce("Абрикос");
    }

    @Test
    void createThenGet_readsGameBackFromDatabase() throws Exception {
        long id = givenGame("Азул", "Сімейна", "1450.00");

        mockMvc.perform(get("/api/games/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Азул"))
                .andExpect(jsonPath("$.genre").value("Сімейна"))
                .andExpect(jsonPath("$.price").value(1450.00))
                .andExpect(jsonPath("$.playTimeMinutes").value(30));
    }

    @Test
    void list_returnsExactlyCreatedGames_andFiltersByGenreIgnoringCase() throws Exception {
        givenGame("Каркасон", "Сімейна", "1150.00");
        givenGame("Діксіт", "Вечірня", "1290.00");
        givenGame("Кодові імена", "Вечірня", "690.00");

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/games").param("genre", "вечірня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Діксіт"))
                .andExpect(jsonPath("$[1].title").value("Кодові імена"));
    }

    @Test
    void update_changesRowInDatabase() throws Exception {
        long id = givenGame("Каркасон", "Сімейна", "1150.00");

        mockMvc.perform(put("/api/games/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                request("Каркасон: Нове видання", "Сімейна", "1250.00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Каркасон: Нове видання"));

        mockMvc.perform(get("/api/games/{id}", id))
                .andExpect(jsonPath("$.price").value(1250.00));
    }

    @Test
    void update_returns404ForMissingGame() throws Exception {
        mockMvc.perform(put("/api/games/{id}", 999_999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request("X", "Y", "1.00"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void page_size10_overTwentyFiveGames_returnsTenAndTotals() throws Exception {
        for (int i = 1; i <= 25; i++) {
            givenGame("Гра " + i, "Сімейна", String.valueOf(100 + i));
        }

        mockMvc.perform(get("/api/games/page").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.content[0].title").value("Гра 1"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3));

        mockMvc.perform(get("/api/games/page").param("page", "1").param("size", "10"))
                .andExpect(jsonPath("$.content[0].title").value("Гра 11"));

        mockMvc.perform(get("/api/games/page").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.content.length()").value(5));
    }

    @Test
    void page_withoutParams_usesDefaults() throws Exception {
        for (int i = 1; i <= 12; i++) {
            givenGame("Гра " + i, "Сімейна", "100.00");
        }

        mockMvc.perform(get("/api/games/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void page_sortsByPriceDescending_andFiltersByGenre() throws Exception {
        givenGame("Уно", "Вечірня", "290.00");
        givenGame("Діксіт", "Вечірня", "1290.00");
        givenGame("Корені", "Стратегія", "2590.00");

        mockMvc.perform(get("/api/games/page").param("sort", "price,desc"))
                .andExpect(jsonPath("$.content[0].title").value("Корені"))
                .andExpect(jsonPath("$.content[2].title").value("Уно"));

        mockMvc.perform(get("/api/games/page").param("genre", "вечірня").param("sort", "price,desc"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Діксіт"));
    }

    @Test
    void quick_readsViewAndCount_callsFunction() throws Exception {
        givenGame("Уно", "Вечірня", "290.00");        // 30 хв → потрапляє у view
        givenGame("Діксіт", "Вечірня", "1290.00");    // 30 хв → потрапляє у view

        mockMvc.perform(get("/api/games/quick"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].playTimeMinutes").value(30));

        mockMvc.perform(get("/api/games/count").param("genre", "Вечірня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genre").value("Вечірня"))
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void search_findsCreatedGameByWord_andReflectsUpdates() throws Exception {
        long id = givenGame("Каркасон", "Сімейна", "1150.00");
        givenGame("Діксіт", "Вечірня", "1290.00");

        mockMvc.perform(get("/api/games/search").param("q", "каркасон"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));

        // PUT змінює назву → тригер перераховує search_vector
        mockMvc.perform(put("/api/games/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request("Азул", "Сімейна", "1450.00"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/games/search").param("q", "каркасон"))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/games/search").param("q", "азул"))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void delete_removesRow_thenGetReturns404() throws Exception {
        long id = givenGame("Уно", "Вечірня", "290.00");

        mockMvc.perform(delete("/api/games/{id}", id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/games/{id}", id))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/games/{id}", id))
                .andExpect(status().isNotFound());
    }
}
