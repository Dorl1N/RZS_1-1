# Boardgames — магазин настільних ігор

Навчальний проєкт до практичного заняття 1.5 «Покриття власної сутності тестами та обробка
помилок»: backend інтернет-магазину настільних ігор на **Spring Boot 3.4.x, Java 21, Maven**.
У ньому повний CRUD сутності `BoardGame` у пам'яті, валідація вхідних даних, глобальна
обробка помилок в єдиному форматі та тести всіх рівнів.

## Запуск

```bash
./mvnw spring-boot:run
```

Застосунок стартує на `http://localhost:8080`. Дані зберігаються в пам'яті й після
перезапуску повертаються до 5 стартових ігор.

## Ендпоінти

| Метод  | Шлях                     | Успіх | Помилки |
|--------|--------------------------|-------|---------|
| GET    | `/api/games`             | `200`, масив карток; `?genre=` — фільтр (без урахування регістру) | — |
| GET    | `/api/games/{id}`        | `200`, деталі | `404`; `400` — нечисловий id |
| POST   | `/api/games`             | `201`, створена гра | `400` — невалідне тіло або зламаний JSON |
| PUT    | `/api/games/{id}`        | `200`, оновлена гра | `404`; `400` |
| DELETE | `/api/games/{id}`        | `204` без тіла | `404` |

Приклади `curl` зі справжніми відповідями, зокрема для всіх помилок, — у [requests.md](requests.md).

## Обробка помилок

`GlobalExceptionHandler` (`@RestControllerAdvice`) перехоплює винятки з усіх контролерів і
повертає єдиний формат `ErrorResponse`:

```json
{"status":400,"error":"Bad Request","message":"Помилка валідації вхідних даних","details":["price: ціна має бути більшою за 0","title: назва обов'язкова"]}
```

| Виняток | Статус | `details` |
|---|---|---|
| `BoardGameNotFoundException` | 404 | порожній |
| `MethodArgumentNotValidException` (`@Valid` не пройшов) | 400 | `"поле: повідомлення"` для кожного порушення, за абеткою |
| `HttpMessageNotReadableException` (зламаний JSON, поле не того типу) | 400 | порожній |
| `MethodArgumentTypeMismatchException` (`/api/games/abc`) | 400 | порожній |

`@ResponseStatus` з `BoardGameNotFoundException` прибрано: статус і тіло тепер формує обробник.

## Структура

```
com.ua.boardgames
├── domain        BoardGame — доменна модель (без анотацій Spring)
├── repository    BoardGameRepository (інтерфейс) + InMemoryBoardGameRepository
├── service       BoardGameService (інтерфейс) + BoardGameServiceImpl
│   └── mapper    BoardGameMapper: BoardGame ↔ DTO
├── web           BoardGameController, GlobalExceptionHandler (@RestControllerAdvice)
│   └── dto       BoardGameCardDto, BoardGameDetailDto (вихідні),
│                 BoardGameRequest (вхідний, з правилами валідації), ErrorResponse
├── exception     BoardGameNotFoundException
└── config        BoardGameSeeder — стартові 5 ігор
```

## Тести

```bash
./mvnw test
```

39 тестів, усі зелені.

| Тест | Рівень | Що робить |
|---|---|---|
| `BoardGameServiceImplTest` | модульний (Mockito) | сервіс в ізоляції: репозиторій **і** маппер — `mock()`, Spring не запускається |
| `BoardGameMapperTest` | модульний | маппер окремо: domain → картка/деталі, запит → domain без id |
| `BoardGameRequestValidationTest` | модульний | правила Bean Validation через `Validator`, без Spring |
| `BoardGameControllerTest` | інтеграційний, `@WebMvcTest` + `MockMvc` + `jsonPath` | HTTP-контракт: статуси, JSON, структуроване тіло помилок; сервіс — `@MockitoBean` |
| `BoardGameApiIntegrationTest` | end-to-end, `@SpringBootTest` | увесь ланцюжок зі справжніми бінами, нічого не замокано |
| `BoardgamesApplicationTests` | smoke | контекст піднімається |

### Звіт про покриття

**Покрито:**

| Сценарій | Модульний | `@WebMvcTest` | End-to-end | Очікувано |
|---|:-:|:-:|:-:|---|
| `findAll` → список | ✓ | ✓ | ✓ | `200`, масив карток |
| `findAll` із фільтром `?genre=` (і порожнім жанром) | ✓ | ✓ | ✓ | `200`, лише жанр |
| `findById` існуючий | ✓ | ✓ | ✓ | `200`, деталі |
| `findById` неіснуючий | ✓ | ✓ | ✓ | `404` + тіло `ErrorResponse` |
| `findById` з нечисловим id | — | ✓ | — | `400` + тіло |
| `create` валідний (id скидається, призначає сховище) | ✓ | ✓ | ✓ | `201` |
| `create` невалідний: порожні поля, від'ємна ціна, відсутні обов'язкові, `max < min` | ✓ (правила) | ✓ | ✓ | `400` + `details`, сервіс не викликано |
| `create` зі зламаним JSON або полем не того типу | — | ✓ | — | `400` + тіло |
| `update` існуючий (id зі шляху) / неіснуючий / невалідний | ✓ | ✓ | ✓ | `200` / `404` / `400` |
| `delete` існуючий / неіснуючий | ✓ | ✓ | ✓ | `204` без тіла / `404` + тіло |
| маппер: усі поля в обидва боки | ✓ | — | — | — |

**Що не покрито й чому:**

- **405, 415 і неіснуючий шлях не мають формату `ErrorResponse`.** Наприклад, `PATCH /api/games/1`,
  `Content-Type: text/plain`, `/api/nothing`. Ці помилки Spring MVC видає ще до виклику нашого
  контролера, тому їх не бачать обробники для наших винятків. Відповідь — стандартне тіло
  Spring Boot (`timestamp`, `status`, `error`, `path`), приклад у `requests.md`, 9.7. Щоб уніфікувати
  і їх, обробник можна успадкувати від `ResponseEntityExceptionHandler`. Тестів на це немає,
  бо в межах заняття поведінку не змінювали.
- **Непередбачені помилки (500).** Окремого обробника «на все» (`Exception`) немає: він перехоплював би
  й службові винятки Spring (405, 415…) і перетворював їх на 500. Тесту немає, бо в поточному коді
  немає шляху, який кидав би непередбачений виняток.
- **Одночасний доступ до in-memory сховища.** `ConcurrentHashMap` і `AtomicLong` потокобезпечні,
  але конкурентних тестів немає: на занятті вони не передбачені, і їх складно зробити стабільними.
- **`BoardGameSeeder` окремо не тестується.** Його роботу видно опосередковано: контекст
  піднімається, а end-to-end тест очищає саме ці 5 ігор перед кожним тестом.

### JDK 25 і Mockito

Модульний тест мокає клас `BoardGameMapper`. Mockito робить це через Byte Buddy, а версія з
Spring Boot 3.4.13 (1.15.11) на JDK 25 падає з помилкою
`Java 25 (69) is not supported by the current version of Byte Buddy`. Тому в `pom.xml`
задано `<byte-buddy.version>1.17.8</byte-buddy.version>`: тести проходять і на JDK 25, і на Java 21.
