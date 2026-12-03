package com.ua.boardgames.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.boardgames.AbstractIntegrationTest;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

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
