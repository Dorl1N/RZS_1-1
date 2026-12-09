package com.ua.boardgames;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Базовий клас інтеграційних тестів (@SpringBootTest) зі справжніми PostgreSQL і MongoDB у Docker.
 *
 * Singleton-контейнери: по ОДНОМУ статичному контейнеру на весь тестовий прогін, спільні для
 * всіх підкласів. Вони стартують один раз (у static-блоці), а не для кожного тест-класу, тому
 * тести швидші й не воюють за порти. Зупиняє контейнери Testcontainers (Ryuk) після завершення JVM.
 *
 * {@code @DynamicPropertySource} підставляє в Spring адреси цих контейнерів замість значень з
 * application.yaml. Схему в Postgres створює Liquibase, як і в робочій БД. Mongo схеми не має.
 * Обидва контейнери потрібні кожному {@code @SpringBootTest}, бо контекст містить обидва сховища.
 */
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    static {
        POSTGRES.start();
        MONGO.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        // база boardgames усередині контейнера; replicaSetUrl, бо MongoDBContainer — одновузловий replica set
        registry.add("spring.data.mongodb.uri", () -> MONGO.getReplicaSetUrl("boardgames"));
    }
}
