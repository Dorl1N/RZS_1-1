# Boardgames — магазин настільних ігор

Навчальний проєкт (самостійна робота до заняття 1.2): backend інтернет-магазину
настільних ігор на **Spring Boot 3.4.x, Java 21, Maven** з повним CRUD.

## Запуск

```bash
./mvnw spring-boot:run
```

Застосунок стартує на `http://localhost:8080`. Дані зберігаються в пам'яті й після
перезапуску повертаються до стартових.

## Ендпоінти

| Метод  | Шлях                     | Відповідь                                              |
|--------|--------------------------|--------------------------------------------------------|
| GET    | `/api/games`             | перелік карток ігор (`BoardGameCardDto`)               |
| GET    | `/api/games?genre=…`     | перелік, відфільтрований за жанром (без урахування регістру) |
| GET    | `/api/games/{id}`        | одна гра з деталями (`BoardGameDetailDto`); `404`, якщо немає |
| POST   | `/api/games`             | створити гру з `BoardGameRequest` → `201 Created`      |
| PUT    | `/api/games/{id}`        | оновити гру → `200 OK`; `404`, якщо немає              |
| DELETE | `/api/games/{id}`        | видалити гру → `204 No Content`; `404`, якщо немає     |

Приклади `curl` для всіх операцій — у [requests.md](requests.md).

## Структура

```
com.ua.boardgames
├── domain        BoardGame — доменна модель (без анотацій Spring)
├── repository    BoardGameRepository (інтерфейс) + InMemoryBoardGameRepository
├── service       BoardGameService (інтерфейс) + BoardGameServiceImpl
│   └── mapper    BoardGameMapper: BoardGame ↔ DTO
├── web           BoardGameController
│   └── dto       BoardGameCardDto, BoardGameDetailDto (вихідні), BoardGameRequest (вхідний, без id)
├── exception     BoardGameNotFoundException → 404
└── config        BoardGameSeeder — стартові 5 ігор
```

## Тести

```bash
./mvnw test
```
