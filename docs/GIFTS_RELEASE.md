# Первый релиз подарков поверх старого main

На сервере уже работает прежний стек JavaSite. Gift-сервис добавляется к нему
как ещё один контейнер. Эта инструкция относится к существующему
`.github/workflows/deploy-backend.yml`; на сервере изменения агентом не выполнялись.

## До мержа: GitHub

В `Settings → Secrets and variables → Actions` используются уже существующие секреты:

| Секрет | Содержимое |
|---|---|
| `BACKEND_SERVER_HOST` | SSH-адрес действующего сервера |
| `BACKEND_SERVER_PORT` | SSH-порт |
| `BACKEND_SERVER_USER` | Пользователь с доступом к Docker и каталогу деплоя |
| `BACKEND_SERVER_SSH_KEY` | Его приватный SSH-ключ |
| `BACKEND_REMOTE_PATH` | Текущий каталог с серверными Compose-файлами |
| `BACKEND_ENV_FILE` | Полное содержимое production `.env` |
| `GHCR_PULL_USERNAME` | GitHub-пользователь, от имени которого сервер скачивает образы |
| `GHCR_PULL_TOKEN` | Действующий PAT classic с `read:packages` и доступом к пакетам |

Новые отдельные секреты для подарков не требуются. `GITHUB_TOKEN` GitHub создаёт
для workflow автоматически; в YAML уже есть `packages: write` для публикации.
Существующий `GHCR_PULL_TOKEN` должен позволять чтение нового пакета
`ghcr.io/illcersei/gift-service`, если пакет закрытый.

Сверь содержимое `BACKEND_ENV_FILE` с [.env.backend.example](../.env.backend.example).
Сохрани действующие production-пароли и тот же `JWT_SECRET`, который использует
`auth`. GitHub Actions при деплое перезаписывает серверный `.env` этим секретом:
изменения только в серверном файле будут заменены следующим деплоем.

Для подарков используются те же `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`,
`JWT_SECRET`, `SERVER_PORT`, `MONITORING_PORT`, `METRICS_USERNAME` и
`METRICS_PASSWORD`, что и для других Java-сервисов. Дополнительные параметры
необязательны, их значения по умолчанию:

```dotenv
GIFT_SERVER_PORT=8008
GIFT_BIND_ADDRESS=127.0.0.1
```

Порт `MONITORING_PORT=9000` соответствует текущему Prometheus-конфигу.
Для `fight-service` используется `FIGHT_SERVER_PORT=8007`.
Шаблон также содержит параметры RabbitMQ, Kafka, Redis, wallet и Grafana:
они нужны существующему стеку, поэтому не заменяй рабочий `.env` одним блоком gifts.

Workflow проверяет PR в `main`, Java-тесты, сборку fight-сервиса на .NET 10 и
синтаксис production Compose. Публикация и SSH-деплой выполняются только для
`main`. Ручной запуск из `tests` не запускает деплой.
В правилах защиты `main` можно выбрать проверку `Backend tests` (workflow `Deploy Backend Stack`)
после её первого появления в PR. Полный цикл GitHub Actions здесь не запускался.

## До мержа: PostgreSQL на действующем сервере

Создай **новую пустую** базу `gift_db` в том же PostgreSQL, к которому подключаются
остальные сервисы. Владельцем должен быть пользователь из `DB_USER`.

В `psql`, подключённом администратором к нужному PostgreSQL, сначала проверь:

```sql
SELECT datname, pg_get_userbyid(datdba) AS owner
FROM pg_database WHERE datname = 'gift_db';
```

Если строк нет и `DB_USER=postgres`, выполни:

```sql
CREATE DATABASE gift_db OWNER postgres;
```

Если `DB_USER` другой, подставь его роль вместо `postgres`. Команда создаёт
отдельную базу; существующие базы не меняются. Если база уже есть, повторное
создание не требуется — проверь её владельца и доступ пользователя приложения.

На первом запуске gift-сервис сам применит Flyway-миграции V1–V3 и создаст таблицы.
Локальный `gift-db-init` относится к локальным Compose-файлам; production
PostgreSQL находится вне `docker-compose.backend.yml`.
Старые колонки стадий и получения сохраняются для совместимости со старой
локальной базой, но приложение их не использует и не возвращает в API.

## До мержа: маршрут HTTPS

Если Nginx работает на том же сервере, добавь в существующий HTTPS `server`:

```nginx
location /api/v1/gifts/ {
    proxy_pass http://127.0.0.1:8008;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
}
```

В `proxy_pass` после `8008` нет `/`: полный путь `/api/v1/gifts/...` должен
дойти до Spring. Если порт переопределён, укажи значение `GIFT_SERVER_PORT`.
После редактирования сначала проверь `sudo nginx -t`, затем примени конфиг
через `sudo systemctl reload nginx`.

Если reverse proxy работает в контейнере, подключённом к сети приложения,
его upstream — `http://gift-service:8000` при `SERVER_PORT=8000`.
Вариант с `127.0.0.1:8008` относится именно к Nginx на хосте.

## Мерж и деплой

1. Дождись зелёных проверок PR и смержи `tests` в `main`.
2. Открой `Actions → Deploy Backend Stack`. Будут собраны и опубликованы
   изменившиеся образы, включая gift-service, загружены Compose и `.env`,
   обновлены контейнеры и проверено их состояние.
3. Новый gift-сервис получает собственный Docker-том логов `gift_logs`.
   Создавать каталог `logs/gifts` и настраивать для него права не требуется.
4. В этой ветке fight-сервис также переведён с .NET 9 на .NET 10. Его Dockerfile
   сам использует SDK и runtime 10; устанавливать .NET на production-хост
   для запуска контейнера не требуется. На сервере нужны работающие Docker,
   Compose и текущие доступы к PostgreSQL, как для прежнего стека.

Деплой перезапускает изменившиеся контейнеры, поэтому краткий перерыв запросов
возможен. Автоматического отката при ошибке миграции или запуска нет.

## Проверка после деплоя

В каталоге из `BACKEND_REMOTE_PATH`:

```bash
docker compose -f docker-compose.backend.yml ps gift-service
docker compose -f docker-compose.backend.yml logs --tail=100 gift-service
curl -s -o /dev/null -w '%{http_code}\n' https://gorelov.net/api/v1/gifts/groups
```

Ожидается контейнер `healthy` и HTTP `401` без токена: запрос дошёл до сервиса,
и авторизация работает. С действующим JWT `GET /groups` возвращает `200`.
`502` указывает на недоступный upstream; `404` нужно сверять с маршрутом proxy.
Swagger: `https://gorelov.net/api/v1/gifts/swagger-ui/index.html`.

Ошибки первого запуска:

| Ошибка | Что проверить |
|---|---|
| `database "gift_db" does not exist` | База создана именно в PostgreSQL из `DB_HOST` |
| `password authentication failed` | Production `DB_USER` и `DB_PASSWORD` в `BACKEND_ENV_FILE` |
| `permission denied for schema public` | Владелец базы и права роли для миграций |
| `denied` при pull из GHCR | Срок действия токена и его доступ к пакету gift-service |
| `address already in use` для 8008 | Свободный порт или согласованное изменение `GIFT_SERVER_PORT` и proxy |

Фронтенд — отдельный репозиторий. Мерж бэкенда не публикует React-интерфейс.
Для его production-сборки нужен `VITE_GIFTS_URL=/api/v1/gifts`; новый интерфейс
публикуется отдельно. Действие «Уже получил» удалено и из бэкенда, и из фронтенда.

Источники: [GitHub Container Registry](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry),
[Nginx proxy_pass](https://nginx.org/en/docs/http/ngx_http_proxy_module.html#proxy_pass).
