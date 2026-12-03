package com.ua.boardgames.web;

import com.fasterxml.jackson.databind.ObjectMapper;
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
 * END-TO-END тест: піднімається весь застосунок ({@code @SpringBootTest}) зі справжніми бінами:
 * контролер → сервіс → маппер → in-memory репозиторій → {@code GlobalExceptionHandler}.
 * Нічого не замокано, тож тест ловить помилки у зв'язках між шарами, яких не бачать ні
 * модульний тест сервісу, ні {@code @WebMvcTest}.
 *
 * Автономність: {@code @BeforeEach} очищає сховище (зокрема 5 ігор сидера). Кожен тест сам
 * створює потрібні дані через API й не залежить від інших тестів.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BoardGameApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BoardGameRepository repository;

    @BeforeEach
    void clearStorage() {
        repository.deleteAll();
    }

    private String json(String title, String genre, String price) throws Exception {
        return objectMapper.writeValueAsString(new BoardGameRequest(title, "Видавець", genre,
                new BigDecimal(price), 2, 4, 30, 8, "/covers/test.jpg", "Опис"));
    }

    private long givenGame(String title, String genre) throws Exception {
        String body = mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(title, genre, "1000.00")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void fullCrudFlow_throughAllLayers() throws Exception {
        long id = givenGame("Азул", "Сімейна");

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Азул"));

        mockMvc.perform(put("/api/games/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Азул: Вітражі Синтри", "Сімейна", "1550.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mockMvc.perform(get("/api/games/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Азул: Вітражі Синтри"))
                .andExpect(jsonPath("$.price").value(1550.00));

        mockMvc.perform(delete("/api/games/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/games/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Гру з id=" + id + " не знайдено"));
    }

    @Test
    void genreFilter_ignoresCase() throws Exception {
        givenGame("Діксіт", "Вечірня");
        givenGame("Каркасон", "Сімейна");

        mockMvc.perform(get("/api/games").param("genre", "вечірня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Діксіт"));
    }

    @Test
    void invalidBody_isRejectedBeforeReachingStorage() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(" ", "Сімейна", "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.length()").value(2));

        mockMvc.perform(get("/api/games"))
                .andExpect(jsonPath("$.length()").value(0));   // нічого не збережено
    }

    @Test
    void updateAndDeleteOfMissingGame_return404InSameFormat() throws Exception {
        mockMvc.perform(put("/api/games/{id}", 999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Азул", "Сімейна", "1450.00")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));

        mockMvc.perform(delete("/api/games/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }
}
