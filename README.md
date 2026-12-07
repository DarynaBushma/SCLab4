# Лабораторна робота №4: JWT-аутентифікація, Argon2, RBAC та автотести в CI

Веб-сервіс обліку витрат на базі **Java 21** та **Spring Boot 4.1.1** із безсесійною аутентифікацією **Access JWT**, хешуванням паролів за стандартом **Argon2id**, рольовою моделлю доступу (**RBAC**: `user`, `auditor`, `admin`) та модульними і End-to-End тестами у GitHub Actions CI.

## Безпекова модель
* **Хешування паролів:** `Argon2PasswordEncoder` (`bcprov-jdk18on`).
* **Публічні ендпоінти:** `POST /register` (роль за замовчуванням `user`), `POST /login` (видає `access_token` із claims `sub`, `username`, `roles`), `GET /healthz/live`, `GET /healthz/ready`.
* **Захищені запити:** заголовок `Authorization: Bearer <Access Token>`.
* **Ролі (`user`, `auditor`, `admin`):**
  * `user`: доступ лише до власних ресурсів (чужі ресурси → `404 Not Found`, адмін-маршрути → `403 Forbidden`).
  * `auditor`: режим Read-Only для перегляду користувачів і витрат (`403 Forbidden` на модифікацію).
  * `admin`: повний доступ (глобальні категорії `POST /category/global`, керування ролями `PATCH /user/{id}/role`, видалення користувачів і записів).
* **Початкові системні користувачі:** `admin` та `auditor` (паролі налаштовуються через змінні середовища `APP_ADMIN_PASSWORD` та `APP_AUDITOR_PASSWORD`).

## Автоматизовані тести та CI
* **Модульні тести (`AuthAndClockUnitTest`):** перевірка хешування/верифікації Argon2id, генерації/валідації JWT claims і фіксованого `Clock` для `/healthz/live`.
* **End-to-End тести (`SecurityAndRbacE2ETest`):** реєстрація, логін, `401`, `403` на `POST /category/global`, ізоляція між користувачами (`404`), матриця `auditor`/`admin` та списання коштів.
* **GitHub Actions CI (`.github/workflows/ci.yml`):** запускає `mvn checkstyle:check`, проганяє тести з сервісом `postgres:16`, збирає Docker-образ та перевіряє `docker compose config`.

## Інструкція щодо локального запуску через Docker Compose
1. Клонуйте репозиторій:
   ```bash
   git clone https://github.com/DarynaBushma/SCLab4.git
   cd SCLab4
   ```
2. Запустіть сервіси:
   ```bash
   docker compose up -d --build
   ```
3. Перевірка лінтера та тестів:
   ```bash
   ./mvnw checkstyle:check test
   ```

## Колекція Bruno OpenCollection
Директорія `bruno_collection/` містить YAML-запити для аутентифікації (`/register`, `/login`), перевірки ролей RBAC та операцій із категоріями, рахунками і витратами.
