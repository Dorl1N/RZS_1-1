package com.ua.boardgames.web;

import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.service.BoardGameService;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import com.ua.boardgames.web.dto.GenreCountDto;
import com.ua.boardgames.web.dto.PageDto;
import com.ua.boardgames.web.dto.QuickGameDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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

    // --- 2.3: пагінація і сортування ---

    private Pageable capturePageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(boardGameService).findPage(any(), any(), captor.capture());
        return captor.getValue();
    }

    @Test
    void page_buildsPageableFromRequestParams() throws Exception {
        when(boardGameService.findPage(any(), any(), any()))
                .thenReturn(new PageDto<>(List.of(), 1, 5, 25, 5));

        mockMvc.perform(get("/api/games/page")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "price,desc")
                        .param("sort", "title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(5));

        Pageable pageable = capturePageable();
        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(5);
        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("price"), Sort.Order.asc("title"));
    }

    @Test
    void page_withoutParams_usesPageableDefault() throws Exception {
        when(boardGameService.findPage(any(), any(), any()))
                .thenReturn(new PageDto<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/games/page")).andExpect(status().isOk());

        Pageable pageable = capturePageable();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).containsExactly(Sort.Order.asc("id"));
    }

    @Test
    void page_passesFiltersToService() throws Exception {
        when(boardGameService.findPage(any(), any(), any()))
                .thenReturn(new PageDto<>(List.of(
                        new BoardGameCardDto(3L, "Діксіт", "Libellud", new BigDecimal("1290.00"), "/covers/dixit.jpg")),
                        0, 10, 1, 1));

        mockMvc.perform(get("/api/games/page").param("genre", "Вечірня").param("players", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Діксіт"));

        verify(boardGameService).findPage(eq("Вечірня"), eq(4), any(Pageable.class));
    }

    @Test
    void search_passesQueryToService() throws Exception {
        when(boardGameService.search("кооперативна гра")).thenReturn(List.of(
                new BoardGameCardDto(7L, "Пандемія", "Z-Man Games", new BigDecimal("1590.00"), "/covers/pandemic.jpg")));

        mockMvc.perform(get("/api/games/search").param("q", "кооперативна гра"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Пандемія"));
    }

    @Test
    void search_withoutQ_returns400() throws Exception {
        mockMvc.perform(get("/api/games/search")).andExpect(status().isBadRequest());
    }

    @Test
    void quickAndCount_returnServiceResults() throws Exception {
        when(boardGameService.findQuickGames()).thenReturn(List.of(
                new QuickGameDto(4L, "Кодові імена", "Вечірня", 15, new BigDecimal("690.00"))));
        when(boardGameService.countByGenre("Вечірня")).thenReturn(new GenreCountDto("Вечірня", 6));

        mockMvc.perform(get("/api/games/quick"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playTimeMinutes").value(15));
        mockMvc.perform(get("/api/games/count").param("genre", "Вечірня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(6));
    }
}
