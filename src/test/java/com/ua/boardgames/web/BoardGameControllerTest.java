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
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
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
 * ІНТЕГРАЦІЙНИЙ тест веб-шару (slice-тест).
 *
 * {@code @WebMvcTest} піднімає лише MVC-частину: контролер, Jackson, валідацію та
 * {@code @RestControllerAdvice} ({@link GlobalExceptionHandler}). Сервіс підмінено моком
 * ({@code @MockitoBean} — наступник застарілого {@code @MockBean}). {@link MockMvc} виконує
 * HTTP-запити без справжнього сервера, а {@code jsonPath} перевіряє JSON-відповідь.
 */
@WebMvcTest(BoardGameController.class)
class BoardGameControllerTest {

    private static final String REQUEST_JSON = """
            {"title":"Азул","publisher":"Plan B Games","genre":"Сімейна","price":1450.00,
             "minPlayers":2,"maxPlayers":4,"playTimeMinutes":45,"minAge":8,
             "coverUrl":"/covers/azul.jpg","description":"Опис"}
            """;

    private static final String INVALID_JSON = """
            {"title":"  ","publisher":"Plan B Games","genre":"Сімейна","price":-10,
             "minPlayers":2,"maxPlayers":4}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BoardGameService boardGameService;

    private BoardGameDetailDto detail(Long id) {
        return new BoardGameDetailDto(id, "Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 2, 4, 45, 8, "/covers/azul.jpg", "Опис");
    }

    /** Спільна перевірка тіла 404 у форматі ErrorResponse. */
    private static ResultActions expectNotFoundBody(ResultActions result, long id) throws Exception {
        return result.andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Гру з id=" + id + " не знайдено"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details").isEmpty());
    }

    /** Спільна перевірка тіла 400 у форматі ErrorResponse. */
    private static ResultActions expectBadRequestBody(ResultActions result, String message) throws Exception {
        return result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.details").isArray());
    }

    // --- GET список ---

    @Test
    void list_returns200WithCards() throws Exception {
        when(boardGameService.findAll(null)).thenReturn(List.of(
                new BoardGameCardDto(1L, "Каркасон", "Hans im Glück",
                        new BigDecimal("1150.00"), "/covers/carcassonne.jpg")));

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Каркасон"))
                .andExpect(jsonPath("$[0].publisher").value("Hans im Glück"))
                .andExpect(jsonPath("$[0].price").value(1150.00))
                .andExpect(jsonPath("$[0].coverUrl").value("/covers/carcassonne.jpg"))
                // картка — вузький DTO: деталей у переліку немає
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    void list_passesGenreFilterToService() throws Exception {
        when(boardGameService.findAll("Вечірня")).thenReturn(List.of(
                new BoardGameCardDto(3L, "Діксіт", "Libellud",
                        new BigDecimal("1290.00"), "/covers/dixit.jpg")));

        mockMvc.perform(get("/api/games").param("genre", "Вечірня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Діксіт"));
    }

    // --- GET один ---

    @Test
    void getOne_returns200WithDetail() throws Exception {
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
    void getOne_missing_returns404WithErrorBody() throws Exception {
        when(boardGameService.findById(999L)).thenThrow(new BoardGameNotFoundException(999L));

        expectNotFoundBody(mockMvc.perform(get("/api/games/999")), 999);
    }

    @Test
    void getOne_nonNumericId_returns400WithErrorBody() throws Exception {
        expectBadRequestBody(mockMvc.perform(get("/api/games/abc")),
                "Некоректне значення параметра 'id': abc");

        verify(boardGameService, never()).findById(any());
    }

    // --- POST ---

    @Test
    void create_valid_returns201WithCreatedGame() throws Exception {
        when(boardGameService.create(any(BoardGameRequest.class))).thenReturn(detail(6L));

        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Азул"));
    }

    @Test
    void create_invalid_returns400WithDetails_andDoesNotCallService() throws Exception {
        expectBadRequestBody(mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON)),
                "Помилка валідації вхідних даних")
                .andExpect(jsonPath("$.details", hasSize(2)))
                // details відсортовано: спершу price, потім title
                .andExpect(jsonPath("$.details[0]").value("price: ціна має бути більшою за 0"))
                .andExpect(jsonPath("$.details[1]").value("title: назва обов'язкова"));

        verify(boardGameService, never()).create(any());
    }

    @Test
    void create_missingRequiredFields_returns400ListingEachField() throws Exception {
        expectBadRequestBody(mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Азул\"}")),
                "Помилка валідації вхідних даних")
                .andExpect(jsonPath("$.details", hasSize(5)))
                .andExpect(jsonPath("$.details", hasItem("genre: жанр обов'язковий")))
                .andExpect(jsonPath("$.details", hasItem("price: ціна обов'язкова")));

        verify(boardGameService, never()).create(any());
    }

    @Test
    void create_maxPlayersLessThanMin_returns400() throws Exception {
        expectBadRequestBody(mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Азул","publisher":"Plan B Games","genre":"Сімейна",
                                 "price":1450.00,"minPlayers":4,"maxPlayers":2}
                                """)),
                "Помилка валідації вхідних даних")
                .andExpect(jsonPath("$.details[0]")
                        .value("playersRangeValid: maxPlayers має бути не меншим за minPlayers"));

        verify(boardGameService, never()).create(any());
    }

    @Test
    void create_malformedJson_returns400WithErrorBody() throws Exception {
        expectBadRequestBody(mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Азул\", ")),
                "Тіло запиту не є коректним JSON для гри")
                .andExpect(jsonPath("$.details").isEmpty());

        verify(boardGameService, never()).create(any());
    }

    @Test
    void create_wrongFieldType_returns400WithErrorBody() throws Exception {
        expectBadRequestBody(mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST_JSON.replace("1450.00", "\"дорого\""))),
                "Тіло запиту не є коректним JSON для гри");

        verify(boardGameService, never()).create(any());
    }

    // --- PUT ---

    @Test
    void update_valid_returns200WithUpdatedGame() throws Exception {
        when(boardGameService.update(eq(1L), any(BoardGameRequest.class))).thenReturn(detail(1L));

        mockMvc.perform(put("/api/games/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Азул"));
    }

    @Test
    void update_missing_returns404WithErrorBody() throws Exception {
        when(boardGameService.update(eq(999L), any(BoardGameRequest.class)))
                .thenThrow(new BoardGameNotFoundException(999L));

        expectNotFoundBody(mockMvc.perform(put("/api/games/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST_JSON)), 999);
    }

    @Test
    void update_invalid_returns400_andDoesNotCallService() throws Exception {
        expectBadRequestBody(mockMvc.perform(put("/api/games/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON)),
                "Помилка валідації вхідних даних")
                .andExpect(jsonPath("$.details", hasItem(containsString("price"))));

        verify(boardGameService, never()).update(any(), any());
    }

    // --- DELETE ---

    @Test
    void delete_existing_returns204WithoutBody() throws Exception {
        mockMvc.perform(delete("/api/games/2"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(boardGameService).delete(2L);
    }

    @Test
    void delete_missing_returns404WithErrorBody() throws Exception {
        doThrow(new BoardGameNotFoundException(999L)).when(boardGameService).delete(999L);

        expectNotFoundBody(mockMvc.perform(delete("/api/games/999")), 999);
    }
}
