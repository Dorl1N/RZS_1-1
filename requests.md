# Приклади запитів — Заняття 1.1

Бек має бути запущений: `./mvnw spring-boot:run` (порт 8080).

На 1.1 лише **два GET-ендпоінти** (перегляд). Дані задаються в `BoardGameSeeder`.

---

## 1. Перелік ігор (картки)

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

Красивий вивід (якщо встановлено `jq`):
```bash
curl -s http://localhost:8080/api/games | jq
```

---

## 2. Одна гра з деталями

```bash
curl http://localhost:8080/api/games/1
```

Очікувана відповідь:
```json
{
  "id": 1,
  "title": "Каркасон",
  "publisher": "Hans im Glück",
  "price": 1150.00,
  "minPlayers": 2,
  "maxPlayers": 5,
  "playTimeMinutes": 35,
  "minAge": 7,
  "coverUrl": "/covers/carcassonne.jpg",
  "description": "Гравці по черзі викладають тайли й будують середньовічні міста, дороги та монастирі."
}
```

---

## 3. Гра, якої немає → 404

```bash
curl -i http://localhost:8080/api/games/999
```

Очікувано: перший рядок `HTTP/1.1 404`, тіло:
```json
{ "timestamp": "...", "status": 404, "error": "Not Found", "path": "/api/games/999" }
```
