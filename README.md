# Boardgames — магазин настільних ігор

Навчальний проєкт (самостійна робота до заняття 1.1): backend інтернет-магазину
настільних ігор на **Spring Boot 3.4.x, Java 21, Maven**.

## Запуск

```bash
./mvnw spring-boot:run
```

Застосунок стартує на `http://localhost:8080`.

## Ендпоінти

| Метод | Шлях              | Відповідь                                   |
|-------|-------------------|---------------------------------------------|
| GET   | `/api/games`      | перелік карток ігор (`BoardGameCardDto`)    |
| GET   | `/api/games/{id}` | одна гра з деталями (`BoardGameDetailDto`); `404`, якщо немає |

Приклади `curl` — у [requests.md](requests.md).

## Структура

```
com.ua.boardgames
├── domain        BoardGame — доменна модель (без анотацій Spring)
├── repository    BoardGameRepository (інтерфейс) + InMemoryBoardGameRepository
├── service       BoardGameService (інтерфейс) + BoardGameServiceImpl
│   └── mapper    BoardGameMapper: BoardGame → DTO
├── web           BoardGameController
│   └── dto       BoardGameCardDto, BoardGameDetailDto (record)
├── exception     BoardGameNotFoundException → 404
└── config        BoardGameSeeder — стартові 5 ігор
```

## Тести

```bash
./mvnw test
```
