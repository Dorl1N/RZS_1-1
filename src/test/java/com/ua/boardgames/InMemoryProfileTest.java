package com.ua.boardgames;

import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.repository.InMemoryBoardGameRepository;
import com.ua.boardgames.service.BoardGameService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DIP на практиці: під профілем {@code inmemory} застосунок стартує без БД (Docker не
 * потрібен), а ТОЙ САМИЙ сервіс працює з іншою реалізацією {@link BoardGameRepository}.
 */
@SpringBootTest
@ActiveProfiles("inmemory")
class InMemoryProfileTest {

    @Autowired
    private BoardGameRepository repository;

    @Autowired
    private BoardGameService service;

    @Autowired
    private ApplicationContext context;

    @Test
    void usesInMemoryRepositoryWithoutDatabase() {
        assertThat(repository).isInstanceOf(InMemoryBoardGameRepository.class);
        assertThat(context.getBeanNamesForType(DataSource.class)).isEmpty();
    }

    @Test
    void serviceWorksOnTopOfInMemoryRepository() {
        // BoardGameSeeder під цим профілем наповнює пам'ять 5 стартовими іграми
        assertThat(service.findAll(null)).hasSize(5);
    }
}
