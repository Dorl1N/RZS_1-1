package com.ua.boardgames.web;

import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.service.BoardGameService;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Тест веб-шару: піднімаємо лише контролер (@WebMvcTest), сервіс замокано.
 */
@WebMvcTest(BoardGameController.class)
class BoardGameControllerTest {

    private static final String REQUEST_JSON = """
            {"title":"Азул","publisher":"Plan B Games","genre":"Сімейна","price":1450.00,
             "minPlayers":2,"maxPlayers":4,"playTimeMinutes":45,"minAge":8,
             "coverUrl":"/covers/azul.jpg","description":"Опис"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BoardGameService boardGameService;

    private BoardGameDetailDto detail(Long id) {
        return new BoardGameDetailDto(id, "Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 2, 4, 45, 8, "/covers/azul.jpg", "Опис");
    }

    @Test
    void list_returnsGameCards() throws Exception {
        when(boardGameService.findAll(null)).thenReturn(List.of(
                new BoardGameCardDto(1L, "Каркасон", "Hans im Glück",
                        new BigDecimal("1150.00"), "/covers/carcassonne.jpg")
        ));

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Каркасон"))
                .andExpect(jsonPath("$[0].publisher").value("Hans im Glück"))
                .andExpect(jsonPath("$[0].coverUrl").value("/covers/carcassonne.jpg"));
    }

    @Test
    void list_passesGenreFilterToService() throws Exception {
        when(boardGameService.findAll("Вечірня")).thenReturn(List.of(
                new BoardGameCardDto(3L, "Діксіт", "Libellud",
                        new BigDecimal("1290.00"), "/covers/dixit.jpg")
        ));

        mockMvc.perform(get("/api/games").param("genre", "Вечірня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Діксіт"));
    }

    @Test
    void getOne_returnsGameDetail() throws Exception {
        when(boardGameService.findById(1L)).thenReturn(detail(1L));

        mockMvc.perform(get("/api/games/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.genre").value("Сімейна"))
                .andExpect(jsonPath("$.minPlayers").value(2))
                .andExpect(jsonPath("$.maxPlayers").value(4))
                .andExpect(jsonPath("$.playTimeMinutes").value(45))
                .andExpect(jsonPath("$.minAge").value(8))
                .andExpect(jsonPath("$.description").value("Опис"));
    }

    @Test
    void getOne_returns404WhenMissing() throws Exception {
        when(boardGameService.findById(999L)).thenThrow(new BoardGameNotFoundException(999L));

        mockMvc.perform(get("/api/games/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_returns201WithCreatedGame() throws Exception {
        when(boardGameService.create(any(BoardGameRequest.class))).thenReturn(detail(6L));

        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Азул"));
    }

    @Test
    void update_returns200WithUpdatedGame() throws Exception {
        when(boardGameService.update(eq(1L), any(BoardGameRequest.class))).thenReturn(detail(1L));

        mockMvc.perform(put("/api/games/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Азул"));
    }

    @Test
    void update_returns404WhenMissing() throws Exception {
        when(boardGameService.update(eq(999L), any(BoardGameRequest.class)))
                .thenThrow(new BoardGameNotFoundException(999L));

        mockMvc.perform(put("/api/games/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/games/2"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(boardGameService).delete(2L);
    }

    @Test
    void delete_returns404WhenMissing() throws Exception {
        doThrow(new BoardGameNotFoundException(999L)).when(boardGameService).delete(999L);

        mockMvc.perform(delete("/api/games/999"))
                .andExpect(status().isNotFound());
    }

    // --- 1.3: валідація вхідного DTO (@Valid) ---

    private static final String INVALID_JSON = """
            {"title":"  ","publisher":"Plan B Games","genre":"Сімейна","price":-10,
             "minPlayers":2,"maxPlayers":4}
            """;

    @Test
    void create_returns400WhenBodyInvalid_andDoesNotCallService() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON))
                .andExpect(status().isBadRequest());

        verify(boardGameService, never()).create(any());
    }

    @Test
    void create_returns400WhenRequiredFieldsMissing() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Азул\"}"))
                .andExpect(status().isBadRequest());

        verify(boardGameService, never()).create(any());
    }

    @Test
    void create_returns400WhenMaxPlayersLessThanMin() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Азул","publisher":"Plan B Games","genre":"Сімейна",
                                 "price":1450.00,"minPlayers":4,"maxPlayers":2}
                                """))
                .andExpect(status().isBadRequest());

        verify(boardGameService, never()).create(any());
    }

    @Test
    void update_returns400WhenBodyInvalid_andDoesNotCallService() throws Exception {
        mockMvc.perform(put("/api/games/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON))
                .andExpect(status().isBadRequest());

        verify(boardGameService, never()).update(any(), any());
    }
}
