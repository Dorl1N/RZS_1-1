package com.ua.boardgames;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Контекст застосунку піднімається. З 2.3 йому потрібна БД, тому клас успадковує
 * {@link AbstractIntegrationTest} (PostgreSQL у Testcontainers).
 */
@SpringBootTest
class BoardgamesApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
    }

}
