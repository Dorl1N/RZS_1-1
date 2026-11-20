package com.ua.boardgames.service;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.service.mapper.BoardGameMapper;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * UNIT-тест сервісу: репозиторій замокано, маппер справжній.
 */
class BoardGameServiceImplTest {

    private final BoardGameRepository repository = mock(BoardGameRepository.class);
    private final BoardGameMapper mapper = new BoardGameMapper();
    private final BoardGameService service = new BoardGameServiceImpl(repository, mapper);

    private BoardGame sampleGame() {
        return new BoardGame(1L, "Каркасон", "Hans im Glück", new BigDecimal("1150.00"),
                2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис");
    }

    @Test
    void findAll_mapsGamesToCards() {
        when(repository.findAll()).thenReturn(List.of(sampleGame()));

        List<BoardGameCardDto> cards = service.findAll();

        assertThat(cards).hasSize(1);
        BoardGameCardDto card = cards.get(0);
        assertThat(card.id()).isEqualTo(1L);
        assertThat(card.title()).isEqualTo("Каркасон");
        assertThat(card.publisher()).isEqualTo("Hans im Glück");
        assertThat(card.coverUrl()).isEqualTo("/covers/carcassonne.jpg");
    }

    @Test
    void findById_returnsFullDetail() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleGame()));

        BoardGameDetailDto detail = service.findById(1L);

        assertThat(detail.id()).isEqualTo(1L);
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
}
