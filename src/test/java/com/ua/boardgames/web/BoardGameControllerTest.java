package com.ua.boardgames.web;

import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.service.BoardGameService;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Тест веб-шару: піднімаємо лише контролер (@WebMvcTest), сервіс замокано.
 */
@WebMvcTest(BoardGameController.class)
class BoardGameControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BoardGameService boardGameService;

    @Test
    void list_returnsGameCards() throws Exception {
        when(boardGameService.findAll()).thenReturn(List.of(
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
    void getOne_returnsGameDetail() throws Exception {
        when(boardGameService.findById(1L)).thenReturn(new BoardGameDetailDto(
                1L, "Каркасон", "Hans im Glück", new BigDecimal("1150.00"),
                2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис гри"));

        mockMvc.perform(get("/api/games/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.minPlayers").value(2))
                .andExpect(jsonPath("$.maxPlayers").value(5))
                .andExpect(jsonPath("$.playTimeMinutes").value(35))
                .andExpect(jsonPath("$.minAge").value(7))
                .andExpect(jsonPath("$.description").value("Опис гри"));
    }

    @Test
    void getOne_returns404WhenMissing() throws Exception {
        when(boardGameService.findById(999L)).thenThrow(new BoardGameNotFoundException(999L));

        mockMvc.perform(get("/api/games/999"))
                .andExpect(status().isNotFound());
    }
}
