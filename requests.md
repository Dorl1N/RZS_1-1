# Приклади запитів — Заняття 1.5 (тести й глобальна обробка помилок)

Бек має бути запущений: `./mvnw spring-boot:run` (порт 8080).

Усі операції: перелік, фільтр за жанром, одна гра, створення, оновлення, видалення.
Розділ 9 — помилки. Усі вони повертаються в єдиному форматі `ErrorResponse`
(`status`, `error`, `message`, `details`), який формує `GlobalExceptionHandler`.

> Дані зберігаються в пам'яті: після перезапуску застосунку повертаються 5 стартових
> ігор із `BoardGameSeeder`. Відповіді нижче отримано, коли запити виконували по черзі
> одразу після запуску.

---

## 1. Перелік ігор

```bash
curl http://localhost:8080/api/games
```

Очікувана відповідь:
```json
[
  { "id": 1, "title": "Каркасон", "publisher": "Hans im Glück", "price": 1150.00, "coverUrl": "/covers/carcassonne.jpg" },
  { "id": 2, "title": "Колонізатори", "publisher": "KOSMOS", "price": 1690.00, "coverUrl": "/covers/catan.jpg" },
  { "id": 3, "title": "Діксіт", "publisher": "Libellud", "price": 1290.00, "coverUrl": "/covers/dixit.jpg" },
  { "id": 4, "title": "Кодові імена", "publisher": "Czech Games Edition", "price": 690.00, "coverUrl": "/covers/codenames.jpg" },
  { "id": 5, "title": "Квиток на потяг: Європа", "publisher": "Days of Wonder", "price": 1990.00, "coverUrl": "/covers/ticket-to-ride-europe.jpg" }
]
```

## 2. Перелік із фільтром за жанром

Жанри в стартових даних: `Сімейна`, `Стратегія`, `Вечірня`. Регістр не важливий.

```bash
curl -G http://localhost:8080/api/games --data-urlencode "genre=Вечірня"
```

Очікувана відповідь (лише ігри цього жанру):
```json
[
  { "id": 3, "title": "Діксіт", "publisher": "Libellud", "price": 1290.00, "coverUrl": "/covers/dixit.jpg" },
  { "id": 4, "title": "Кодові імена", "publisher": "Czech Games Edition", "price": 690.00, "coverUrl": "/covers/codenames.jpg" }
]
```

> **Чому `--data-urlencode`?** Кирилицю в URL треба кодувати. Якщо написати
> `curl "http://localhost:8080/api/games?genre=Вечірня"`, curl відправить «сирі» байти
> UTF-8, і вбудований Tomcat відповість `400 Bad Request`. Браузер кодує адресу сам,
> тому там можна писати просто `?genre=Вечірня`. Еквівалент у закодованому вигляді:
> `curl "http://localhost:8080/api/games?genre=%D0%92%D0%B5%D1%87%D1%96%D1%80%D0%BD%D1%8F"`.

## 3. Одна гра з деталями

```bash
curl http://localhost:8080/api/games/1
```

Очікувана відповідь:
```json
{
  "id": 1,
  "title": "Каркасон",
  "publisher": "Hans im Glück",
  "genre": "Сімейна",
  "price": 1150.00,
  "minPlayers": 2,
  "maxPlayers": 5,
  "playTimeMinutes": 35,
  "minAge": 7,
  "coverUrl": "/covers/carcassonne.jpg",
  "description": "Гравці по черзі викладають тайли й будують середньовічні міста, дороги та монастирі."
}
```

Неіснуючий id:

```bash
curl -i http://localhost:8080/api/games/999
```

Очікувано: `HTTP/1.1 404`, тіло:
```json
{"status":404,"error":"Not Found","message":"Гру з id=999 не знайдено","details":[]}
```

## 4. Створити гру (POST → 201 Created)

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Азул",
    "publisher": "Plan B Games",
    "genre": "Сімейна",
    "price": 1450.00,
    "minPlayers": 2,
    "maxPlayers": 4,
    "playTimeMinutes": 45,
    "minAge": 8,
    "coverUrl": "/covers/azul.jpg",
    "description": "Викладайте візерунки з кольорової плитки, щоб прикрасити стіни королівського палацу."
  }'
```

Очікувано: `HTTP/1.1 201` і створена гра з призначеним `id`:
```json
{
  "id": 6,
  "title": "Азул",
  "publisher": "Plan B Games",
  "genre": "Сімейна",
  "price": 1450.00,
  "minPlayers": 2,
  "maxPlayers": 4,
  "playTimeMinutes": 45,
  "minAge": 8,
  "coverUrl": "/covers/azul.jpg",
  "description": "Викладайте візерунки з кольорової плитки, щоб прикрасити стіни королівського палацу."
}
```

## 5. Оновити гру (PUT → 200 OK)

```bash
curl -i -X PUT http://localhost:8080/api/games/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Каркасон: Нове видання",
    "publisher": "Hans im Glück",
    "genre": "Сімейна",
    "price": 1250.00,
    "minPlayers": 2,
    "maxPlayers": 5,
    "playTimeMinutes": 45,
    "minAge": 7,
    "coverUrl": "/covers/carcassonne.jpg",
    "description": "Оновлене видання класичної гри з тайлами."
  }'
```

Очікувано: `HTTP/1.1 200` і оновлена гра:
```json
{
  "id": 1,
  "title": "Каркасон: Нове видання",
  "publisher": "Hans im Glück",
  "genre": "Сімейна",
  "price": 1250.00,
  "minPlayers": 2,
  "maxPlayers": 5,
  "playTimeMinutes": 45,
  "minAge": 7,
  "coverUrl": "/covers/carcassonne.jpg",
  "description": "Оновлене видання класичної гри з тайлами."
}
```

## 6. Оновити неіснуючу гру → 404

```bash
curl -i -X PUT http://localhost:8080/api/games/999 \
  -H "Content-Type: application/json" \
  -d '{ "title": "Азул", "publisher": "Plan B Games", "genre": "Сімейна", "price": 1450.00,
        "minPlayers": 2, "maxPlayers": 4 }'
```

Очікувано: `HTTP/1.1 404`, тіло:
```json
{"status":404,"error":"Not Found","message":"Гру з id=999 не знайдено","details":[]}
```

> Тіло має бути валідним (див. розділ 9). Інакше відповідь буде `400`, а не `404`: валідація
> спрацьовує ще до виклику сервісу, тож до пошуку гри за id справа не доходить.

## 7. Видалити гру (DELETE → 204 No Content)

```bash
curl -i -X DELETE http://localhost:8080/api/games/2
```

Очікувано: `HTTP/1.1 204` без тіла. Після цього `curl -i http://localhost:8080/api/games/2`
повертає `404`.

## 8. Видалити неіснуючу гру → 404

```bash
curl -i -X DELETE http://localhost:8080/api/games/999
```

Очікувано: `HTTP/1.1 404`, тіло:
```json
{"status":404,"error":"Not Found","message":"Гру з id=999 не знайдено","details":[]}
```

---

## Перелік після кроків 4–7

```bash
curl http://localhost:8080/api/games
```

```json
[
  { "id": 1, "title": "Каркасон: Нове видання", "publisher": "Hans im Glück", "price": 1250.00, "coverUrl": "/covers/carcassonne.jpg" },
  { "id": 3, "title": "Діксіт", "publisher": "Libellud", "price": 1290.00, "coverUrl": "/covers/dixit.jpg" },
  { "id": 4, "title": "Кодові імена", "publisher": "Czech Games Edition", "price": 690.00, "coverUrl": "/covers/codenames.jpg" },
  { "id": 5, "title": "Квиток на потяг: Європа", "publisher": "Days of Wonder", "price": 1990.00, "coverUrl": "/covers/ticket-to-ride-europe.jpg" },
  { "id": 6, "title": "Азул", "publisher": "Plan B Games", "price": 1450.00, "coverUrl": "/covers/azul.jpg" }
]
```

---

## 9. Помилки в єдиному форматі `ErrorResponse`

Усі відповіді нижче отримано від запущеного застосунку.

| Ситуація | Хто обробляє | Статус |
|---|---|---|
| гру не знайдено (GET/PUT/DELETE) | `handleNotFound` ← `BoardGameNotFoundException` | 404 |
| тіло не пройшло `@Valid` | `handleValidation` ← `MethodArgumentNotValidException` | 400 + `details` |
| зламаний JSON або поле не того типу | `handleUnreadableBody` ← `HttpMessageNotReadableException` | 400 |
| нечисловий id у шляху | `handleTypeMismatch` ← `MethodArgumentTypeMismatchException` | 400 |

### 9.1. Гру не знайдено → 404

```bash
curl -i http://localhost:8080/api/games/999
curl -i -X DELETE http://localhost:8080/api/games/999
```

```
HTTP/1.1 404
{"status":404,"error":"Not Found","message":"Гру з id=999 не знайдено","details":[]}
```

### 9.2. Валідація: порожня назва й від'ємна ціна → 400

Правила записано анотаціями в `BoardGameRequest`:

| Поле | Правило |
|---|---|
| `title`, `publisher`, `genre` | `@NotBlank` |
| `price` | `@NotNull` + `@Positive` |
| `minPlayers`, `maxPlayers` | `@NotNull` + `@Positive` |
| `playTimeMinutes` | `@Positive` (необов'язкове) |
| `minAge` | `@PositiveOrZero` (необов'язкове) |
| `maxPlayers` ≥ `minPlayers` | `@AssertTrue` на `isPlayersRangeValid()` |

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "publisher": "Plan B Games", "genre": "Сімейна", "price": -10,
        "minPlayers": 2, "maxPlayers": 4 }'
```

```
HTTP/1.1 400
{"status":400,"error":"Bad Request","message":"Помилка валідації вхідних даних","details":["price: ціна має бути більшою за 0","title: назва обов'язкова"]}
```

`details` відсортовано за абеткою, тому порядок однаковий від запиту до запиту.
Сервіс при цьому не викликається, тож гра не створюється.

### 9.3. Не задано обов'язкові поля → 400

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "Азул" }'
```

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Помилка валідації вхідних даних",
  "details": [
    "genre: жанр обов'язковий",
    "maxPlayers: максимальна кількість гравців обов'язкова",
    "minPlayers: мінімальна кількість гравців обов'язкова",
    "price: ціна обов'язкова",
    "publisher: видавець обов'язковий"
  ]
}
```

### 9.4. Максимум гравців менший за мінімум → 400

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "Азул", "publisher": "Plan B Games", "genre": "Сімейна", "price": 1450.00,
        "minPlayers": 4, "maxPlayers": 2 }'
```

```json
{"status":400,"error":"Bad Request","message":"Помилка валідації вхідних даних","details":["playersRangeValid: maxPlayers має бути не меншим за minPlayers"]}
```

### 9.5. Зламаний JSON або поле не того типу → 400

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{"title": "Азул", '
```

```
HTTP/1.1 400
{"status":400,"error":"Bad Request","message":"Тіло запиту не є коректним JSON для гри","details":[]}
```

Таку саму відповідь дає `"price": "дорого"`: рядок не перетворюється на число.

### 9.6. Нечисловий id → 400

```bash
curl -i http://localhost:8080/api/games/abc
```

```
HTTP/1.1 400
{"status":400,"error":"Bad Request","message":"Некоректне значення параметра 'id': abc","details":[]}
```

### 9.7. Що НЕ у форматі `ErrorResponse`

Помилки, які Spring видає ще до виклику нашого контролера, мають стандартне тіло Spring Boot:

```bash
curl -i -X PATCH http://localhost:8080/api/games/1                                # 405
curl -i -X POST http://localhost:8080/api/games -H "Content-Type: text/plain" -d x  # 415
curl -i http://localhost:8080/api/nothing                                         # 404
```

```
HTTP/1.1 405
{"timestamp":"2026-12-03T08:40:43.205+00:00","status":405,"error":"Method Not Allowed","path":"/api/games/1"}
```

Чому так, описано в README, у розділі «Що не покрито».
