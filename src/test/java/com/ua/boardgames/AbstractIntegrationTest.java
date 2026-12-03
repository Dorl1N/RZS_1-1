package com.ua.boardgames;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Базовий клас інтеграційних тестів (@SpringBootTest) зі справжнім PostgreSQL у Docker.
 *
 * Singleton-контейнер: ОДИН статичний контейнер на весь тестовий прогін, спільний для всіх
 * підкласів. Він стартує один раз (у static-блоці), а не для кожного тест-класу, тому тести
 * швидші й не воюють за порти. Зупиняє контейнер Testcontainers (Ryuk) після завершення JVM.
 *
 * {@code @DynamicPropertySource} підставляє в Spring адресу, логін і пароль цього контейнера
 * замість значень з application.yaml. Схему в ньому створює Liquibase, як і в робочій БД.
 */
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
