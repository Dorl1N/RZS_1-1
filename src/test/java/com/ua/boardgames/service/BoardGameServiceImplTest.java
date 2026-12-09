package com.ua.boardgames.service;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.domain.Publisher;
import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.service.mapper.BoardGameMapper;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import com.ua.boardgames.web.dto.GenreCountDto;
import com.ua.boardgames.web.dto.PageDto;
import com.ua.boardgames.web.dto.QuickGameDto;
import org.junit.jupiter.api.Test;
import com.ua.boardgames.event.BoardGameDeletedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UNIT-тест сервісу: репозиторій замокано, маппер справжній.
 */
class BoardGameServiceImplTest {

    private final BoardGameRepository repository = mock(BoardGameRepository.class);
    private final BoardGameMapper mapper = new BoardGameMapper();
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final BoardGameService service = new BoardGameServiceImpl(repository, mapper, events);

    private BoardGame sampleGame() {
        return new BoardGame(1L, "Каркасон", new Publisher("Hans im Glück"), "Сімейна",
                new BigDecimal("1150.00"), 2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис");
    }

    private BoardGameRequest sampleRequest() {
        return new BoardGameRequest("Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 2, 4, 45, 8, "/covers/azul.jpg", "Опис");
    }

    @Test
    void findAll_withoutGenre_returnsAllGames() {
        when(repository.findAll()).thenReturn(List.of(sampleGame()));

        List<BoardGameCardDto> cards = service.findAll(null);

        assertThat(cards).hasSize(1);
        BoardGameCardDto card = cards.get(0);
        assertThat(card.id()).isEqualTo(1L);
        assertThat(card.title()).isEqualTo("Каркасон");
        assertThat(card.publisher()).isEqualTo("Hans im Glück");
        assertThat(card.coverUrl()).isEqualTo("/covers/carcassonne.jpg");
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withBlankGenre_returnsAllGames() {
        when(repository.findAll()).thenReturn(List.of(sampleGame()));

        assertThat(service.findAll("  ")).hasSize(1);
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withGenre_filtersThroughRepository() {
        when(repository.findByGenre("Сімейна")).thenReturn(List.of(sampleGame()));

        List<BoardGameCardDto> cards = service.findAll("Сімейна");

        assertThat(cards).extracting(BoardGameCardDto::title).containsExactly("Каркасон");
        verify(repository, never()).findAll();
    }

    @Test
    void findById_returnsFullDetail() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleGame()));

        BoardGameDetailDto detail = service.findById(1L);

        assertThat(detail.id()).isEqualTo(1L);
        assertThat(detail.genre()).isEqualTo("Сімейна");
        assertThat(detail.minPlayers()).isEqualTo(2);
        assertThat(detail.maxPlayers()).isEqualTo(5);
        assertThat(detail.playTimeMinutes()).isEqualTo(35);
        assertThat(detail.minAge()).isEqualTo(7);
        assertThat(detail.description()).isEqualTo("Опис");
    }

    @Test
    void findById_throwsWhenNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BoardGameNotFoundException.class);
    }

    @Test
    void create_savesWithoutIdAndReturnsDetail() {
        List<Long> idsPassedToSave = new ArrayList<>();
        when(repository.save(any())).thenAnswer(inv -> {
            BoardGame g = inv.getArgument(0);
            idsPassedToSave.add(g.getId());
            g.setId(6L);   // як це робить сховище
            return g;
        });

        BoardGameDetailDto created = service.create(sampleRequest());

        assertThat(idsPassedToSave).containsExactly((Long) null);
        assertThat(created.id()).isEqualTo(6L);
        assertThat(created.title()).isEqualTo("Азул");
        assertThat(created.genre()).isEqualTo("Сімейна");
    }

    @Test
    void update_replacesExistingGame() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleGame()));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BoardGameDetailDto updated = service.update(1L, sampleRequest());

        assertThat(updated.id()).isEqualTo(1L);
        assertThat(updated.title()).isEqualTo("Азул");
        assertThat(updated.price()).isEqualByComparingTo("1450.00");
    }

    @Test
    void update_throwsWhenNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, sampleRequest()))
                .isInstanceOf(BoardGameNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void delete_removesExistingGame() {
        when(repository.deleteById(2L)).thenReturn(true);

        service.delete(2L);

        verify(repository).deleteById(2L);
        // 2.6: відгуки гри в Mongo прибере слухач події
        verify(events).publishEvent(new BoardGameDeletedEvent(2L));
    }

    @Test
    void delete_throwsWhenNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(BoardGameNotFoundException.class);
        // гри не було, то й чистити нічого
        verify(events, never()).publishEvent(any(Object.class));
    }

    // --- 2.3: пагінація, view, функція ---

    @Test
    void findPage_mapsSpringPageToPageDto() {
        Pageable pageable = PageRequest.of(1, 2, Sort.by("price"));
        // сторінка 1 по 2 елементи з 5 загалом → 3 сторінки
        when(repository.findPage(null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(sampleGame()), pageable, 5));

        PageDto<BoardGameCardDto> page = service.findPage(null, null, pageable);

        assertThat(page.content()).extracting(BoardGameCardDto::title).containsExactly("Каркасон");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void findPage_sortByPublisherMeansByPublisherName() {
        Pageable byPublisher = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "publisher").and(Sort.by("id")));
        Pageable expected = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "publisher.name").and(Sort.by("id")));
        when(repository.findPage(null, null, expected)).thenReturn(Page.empty(expected));

        service.findPage(null, null, byPublisher);

        verify(repository).findPage(null, null, expected);
    }

    @Test
    void findPage_blankGenreMeansNoFilter() {
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.findPage(null, 4, pageable)).thenReturn(Page.empty(pageable));

        service.findPage("  ", 4, pageable);

        verify(repository).findPage(null, 4, pageable);
    }

    @Test
    void findQuickGames_mapsViewRows() {
        when(repository.findQuickGames()).thenReturn(List.of(new BoardGameRepository.QuickGameRow(
                4L, "Кодові імена", "Вечірня", 15, new BigDecimal("690.00"))));

        List<QuickGameDto> quick = service.findQuickGames();

        assertThat(quick).containsExactly(
                new QuickGameDto(4L, "Кодові імена", "Вечірня", 15, new BigDecimal("690.00")));
    }

    @Test
    void search_trimsQueryAndMapsResults() {
        when(repository.search("Каркасон")).thenReturn(List.of(sampleGame()));

        assertThat(service.search("  Каркасон ")).extracting(BoardGameCardDto::title)
                .containsExactly("Каркасон");
    }

    @Test
    void search_blankQuery_returnsEmptyWithoutTouchingRepository() {
        assertThat(service.search("   ")).isEmpty();
        assertThat(service.search(null)).isEmpty();

        verify(repository, never()).search(any());
    }

    @Test
    void countByGenre_returnsFunctionResult() {
        when(repository.countByGenreFunction("Вечірня")).thenReturn(6L);

        assertThat(service.countByGenre("Вечірня")).isEqualTo(new GenreCountDto("Вечірня", 6));
    }
}
