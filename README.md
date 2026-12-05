# Game Shop

Учебный backend магазина игр на Java 21 и Spring Boot 3.5.10. Проект демонстрирует REST, JPA, SQL, транзакции, обмен событиями Kafka, JUnit 5, Mockito, Testcontainers и GitHub Actions.

## Архитектура

| Модуль | Порт | Ответственность | БД |
| --- | --- | --- | --- |
| game-service | 8081 | Каталог и цены игр | gamesdb |
| order-service | 8082 | Заказы, расчёт стоимости, оплата и статус доставки | orderdb |
| payment-service | 8083 | Имитация платёжного провайдера | paymentdb |
| delivery-service | 8084 | Назначение курьера по событиям Kafka | deliverydb |
| common-libs | — | Общие DTO и контракты событий | — |

```mermaid
sequenceDiagram
    participant Client
    participant Order
    participant Game
    participant Payment
    participant Kafka
    participant Delivery
    Client->>Order: POST /orders
    Order->>Game: GET /games/{id}
    Order-->>Client: 201, PENDING_PAYMENT, сумма
    Client->>Order: POST /orders/pay
    Order->>Payment: POST /api/payments
    Payment-->>Order: результат оплаты
    Order->>Order: сохранить PAID и ожидающее событие
    Order-->>Client: PAID
    Order->>Kafka: OrderPaidEvent (order.events)
    Kafka->>Delivery: оплаченный заказ
    Delivery->>Delivery: сохранить назначение
    Delivery->>Kafka: DeliveryAssignedEvent (delivery.events)
    Kafka->>Order: назначение курьера
    Client->>Order: GET /orders/{id}
    Order-->>Client: DELIVERY_ASSIGNED
```

Цена берётся из каталога и сохраняется в позиции заказа как снимок на момент покупки. Деньги хранятся в BigDecimal / NUMERIC(19,2). В начальном каталоге: Portal 2 — 999.00, Stardew Valley — 1499.00, Hades — 1999.00.

Это демонстрационный платёжный провайдер: CARD всегда успешен, QR всегда отклоняется. Реальные списания не выполняются. Неуспешная оплата окончательна для данного заказа; для новой попытки другим способом нужно создать новый заказ.

## Запуск

Нужны JDK 21, Docker с Linux-контейнерами и доступ к Maven Central / Docker Hub при первом запуске. Все команды выполняются **из корня проекта**. В Windows используйте gradlew.bat, в Linux/macOS — bash ./gradlew. JAVA_HOME должен указывать на JDK 21.

### Весь проект в Docker

```powershell
.\gradlew.bat bootJar
docker compose --profile app up --build -d
docker compose --profile app ps
```

Сборка образов использует локальные JAR, поэтому после изменения Java-кода сначала повторите bootJar. Дождитесь ответа UP от /actuator/health каждого сервиса: контейнер может уже работать, пока Spring ещё запускается.

### Сервисы из IDE

```powershell
docker compose up -d
```

Compose запускает PostgreSQL, Kafka и одноразовый db-init, который создаёт четыре БД, если их ещё нет. Затем запустите в отдельных терминалах:

```powershell
.\gradlew.bat :game-service:bootRun
.\gradlew.bat :payment-service:bootRun
.\gradlew.bat :order-service:bootRun
.\gradlew.bat :delivery-service:bootRun
```

При остановке используйте docker compose --profile app down. Именованные тома с данными сохраняются.

### Конфигурация и схема

Каждый сервис поддерживает DB_URL, DB_USER, DB_PASSWORD и SERVER_PORT. Сервисы обмена событиями используют KAFKA_BOOTSTRAP_SERVERS. order-service дополнительно поддерживает GAME_SERVICE_URL и PAYMENT_SERVICE_URL. Значения для локальной разработки заданы в application.yml; Compose подставляет адреса контейнеров.

Учётные данные postgres/postgres предназначены для локальной демонстрации. Порты Compose опубликованы только на 127.0.0.1.

Если порт занят или зарезервирован Windows, скопируйте .env.example в .env и измените POSTGRES_PORT, KAFKA_PORT или порты API. Например, POSTGRES_PORT=15432 позволяет использовать Compose рядом с уже установленным PostgreSQL. Внутренние адреса контейнеров не меняются. При запуске Java из IDE отдельно укажите соответствующие DB_URL и KAFKA_BOOTSTRAP_SERVERS.

Схемой управляет Flyway; Hibernate проверяет её через ddl-auto=validate. Миграции находятся в src/main/resources/db/migration каждого сервиса.

**Существующие данные:** V1 рассчитаны на пустые БД. Если вы ранее запускали версию с ddl-auto=update, сначала сделайте резервную копию и подготовьте отдельную миграцию старой схемы либо укажите новые пустые БД через DB_URL. Не включайте baseline-on-migrate автоматически: старая схема отличается. Старое написание статуса PAYMENT_SUCCEDED заменено на PAYMENT_SUCCEEDED.

## Пример покупки

PowerShell:

```powershell
Invoke-RestMethod http://localhost:8081/games

$body = @{
    customerId = 1
    address = "Казань, ул. Баумана, 1"
    games = @(
        @{ gameId = 1; quantity = 2 },
        @{ gameId = 3; quantity = 1 }
    )
} | ConvertTo-Json -Depth 4

$order = Invoke-RestMethod http://localhost:8082/orders -Method Post -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body))
$order

$payment = @{ orderId = $order.id; paymentMethod = "CARD" } | ConvertTo-Json
Invoke-RestMethod http://localhost:8082/orders/pay -Method Post -ContentType "application/json" -Body $payment

Invoke-RestMethod "http://localhost:8082/orders/$($order.id)"
```

Ожидаемая сумма — 3997.00. Сразу после оплаты статус PAID; после обработки событий — DELIVERY_ASSIGNED с курьером и временем доставки.

Полную проверку работающих сервисов можно повторить командой pwsh -File scripts/smoke-test.ps1 (или powershell -File scripts/smoke-test.ps1). Она создаёт два демонстрационных заказа и проверяет расчёт суммы, повтор оплаты, доставку через Kafka и отказ QR.

| Метод | URL | Результат |
| --- | --- | --- |
| GET | :8081/games | Каталог |
| GET | :8081/games/{id} | Игра или 404 |
| POST | :8082/orders | 201 и Location созданного заказа |
| GET | :8082/orders/{id} | Заказ или 404 |
| POST | :8082/orders/pay | Результат оплаты |
| POST | :8083/api/payments | Внутренний API платежей |
| GET | :8081–8084/actuator/health | Состояние сервиса |

Swagger UI доступен на /swagger-ui/index.html у каталога, заказов и платежей; спецификация — /v3/api-docs. Для Spring Boot 3.5 используется springdoc 2.8.x согласно [матрице совместимости](https://springdoc.org/v2/).

Ошибочные поля запроса возвращают 400, отсутствующий заказ/игра — 404, конфликт повторной оплаты — 409, недоступность каталога/платежей — 502. REST-ошибки используют Problem Details.

## Надёжность и границы

- Запись оплаты уникальна по order_id. PostgreSQL INSERT ... ON CONFLICT предотвращает дубли при параллельных запросах. Повтор с той же суммой и методом возвращает прежний результат; другой запрос получает 409.
- На время оплаты order-service блокирует строку заказа. Сетевые вызовы ограничены таймаутами. При неопределённом результате HTTP запрос можно повторить: payment-service вернёт существующую оплату.
- Ожидающее событие хранится вместе с бизнес-записью. Фоновая задача публикует его и отмечает отправленным только после подтверждения Kafka. Ошибка отправки оставляет запись для следующей попытки.
- Возможны повторные события при сбое между подтверждением Kafka и обновлением БД. Обработчики идемпотентны: курьер не переназначается и статус не откатывается. Это доставка at least once.
- После двух повторных попыток ошибочное входящее событие уходит в соответствующий топик .DLT. Причину нужно разобрать перед ручным повтором.
- Выборки публикации ограничены 50 записями. Реализация рассчитана на небольшую нагрузку; отдельная outbox-таблица, распределённый захват задач и мониторинг очереди потребуются при масштабировании.
- Нет авторизации, реального эквайринга и управления остатками. Поле customerId задаёт клиент. Этот учебный API не предназначен для публикации в интернет без дальнейшей защиты.

## Тестирование

```powershell
# Unit, HTTP-контракты и MVC-валидация; Docker не нужен
.\gradlew.bat test

# Полные контексты Spring с временными PostgreSQL/Kafka; Docker обязателен
.\gradlew.bat integrationTest

# Все проверки и сборка
.\gradlew.bat build
```

Интеграционные классы имеют суффикс IT, остальные запускаются задачей test. При недоступном Docker интеграционные тесты **падают**, а не пропускаются. Testcontainers создаёт отдельные контейнеры, не использует БД из Compose и удаляет тестовое окружение после завершения.

Проверяются расчёт суммы, ошибки и повторы оплаты, допустимость статусов, валидация, HTTP-контракты, повторная публикация после ошибки Kafka, миграции, SQL JOIN после REST-запроса, откат транзакции, параллельная оплата и обмен Kafka-событиями.

Отчёты каждого сервиса:

- build/reports/tests/test/index.html
- build/reports/tests/integrationTest/index.html
- build/reports/jacoco/test/html/index.html — покрытие быстрыми тестами

Примеры SQL находятся в docs/queries.sql. Для подключения:

```powershell
docker compose exec postgres psql -U postgres -d orderdb
```

## CI и работа с Git

.github/workflows/ci.yml запускается на push и pull request: сначала быстрые тесты, затем интеграционные тесты с Docker, сборка JAR и сквозной сценарий покупки в полном Compose-окружении. Отчёты, логи и JAR сохраняются как артефакты; временные контейнеры удаляются. Секреты и внешний сервер не требуются. Автоматический деплой не настроен.

Если Gradle на Windows сообщает Failed to clean up stale outputs / Unable to delete directory для папки build внутри OneDrive, остановите сборки и перенесите рабочую копию в обычную несинхронизируемую папку. Это проблема файловой системы, а не упавший Java-тест.

Для дальнейших изменений создавайте отдельную ветку, добавляйте тест на изменяемое поведение и открывайте pull request после локальной проверки. Историю Git и удалённый репозиторий нужно создавать в своём аккаунте; в исходной локальной копии метаданных Git не было.

Документация: [Spring Boot / Testcontainers](https://docs.spring.io/spring-boot/3.5/reference/testing/testcontainers.html), [Testcontainers Kafka](https://java.testcontainers.org/modules/kafka/), [тестирование HTTP-клиентов Spring](https://springframework.org/spring/reference/6.2/testing/spring-mvc-test-client.html).
