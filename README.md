# Super-Internet — Backend

<p align="center">
  <img alt="Java" src="https://img.shields.io/badge/Java-25-437291?logo=openjdk&logoColor=white" />
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F?logo=springboot&logoColor=white" />
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white" />
  <img alt="Flyway" src="https://img.shields.io/badge/Flyway-12.4-CC0200?logo=flyway&logoColor=white" />
  <img alt="JWT" src="https://img.shields.io/badge/JWT-HS256-000000?logo=jsonwebtokens&logoColor=white" />
  <img alt="OpenAPI" src="https://img.shields.io/badge/API%20docs-OpenAPI%203.0-85EA2D?logo=swagger&logoColor=black" />
  <img alt="Docker" src="https://img.shields.io/badge/Docker-Compose%20%2B%20image-2496ED?logo=docker&logoColor=white" />
  <img alt="Tests" src="https://img.shields.io/badge/tests-186%20%28JUnit%20%2B%20Testcontainers%29-25A162?logo=junit5&logoColor=white" />
  <a href="./LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-green" /></a>
</p>

The server side of the [Super-Internet](https://github.com/VSCRM/Super-Internet)
internet/TV provider portal: a Spring Boot monolith with a JSON REST API for three roles (Client / Support / Admin) —
authentication (email + password, Google OAuth2, JWT), profile and password management, contracts, payments (a mock
gateway and real card payments through Privat24 / LiqPay), monthly billing with debt handling, a support chat with
ticket closing, equipment management, account deletion and password recovery by email.

**🔗 Frontend repository:** [https://github.com/VSCRM/Super-Internet](https://github.com/VSCRM/Super-Internet) — the
React app that consumes this API (see [Frontend Integration](#frontend-integration)).

**🌐 Frontend demo:** [https://vscrm.github.io/Super-Internet/](https://vscrm.github.io/Super-Internet/)

**📦 Backend repository:**
[https://github.com/VSCRM/Super-Internet_backend](https://github.com/VSCRM/Super-Internet_backend)

**📘 Swagger UI (once the app is running):**
[http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) · raw spec:
[http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

---

## Table of Contents

- [Super-Internet — Backend](#super-internet--backend)
    - [Table of Contents](#table-of-contents)
    - [Features](#features)
    - [Tech Stack](#tech-stack)
    - [Architecture](#architecture)
        - [Layers](#layers)
        - [Design Patterns](#design-patterns)
    - [Authentication and Roles](#authentication-and-roles)
    - [Business Rules](#business-rules)
    - [API Endpoints](#api-endpoints)
    - [Database and Migrations](#database-and-migrations)
    - [Getting Started](#getting-started)
    - [Environment Variables](#environment-variables)
    - [Google Sign-In Setup](#google-sign-in-setup)
    - [Mail Setup](#mail-setup)
    - [Privat24 Payments Setup](#privat24-payments-setup)
    - [Testing](#testing)
    - [API Documentation](#api-documentation)
    - [Deployment](#deployment)
    - [Project Structure](#project-structure)
    - [Security](#security)
    - [Known Limitations](#known-limitations)
    - [Author](#author)
    - [License](#license)

---

## Features

**Client**

- Registration and login (email + password) or sign-in with Google
- Profile: change the full name and phone, create a password (a Google-only account has none) or change it
- Contract: submit a connection contract (Internet / Internet + TV) with an automatically generated equipment ID,
  change its address, cancel it (and submit a new one later)
- Balance top-up in two ways: an instant top-up through the mock gateway, or a real card payment on the Privat24 page
  (LiqPay); payment history, history of monthly tariff charges, recurring payment on/off
- Chat with the support team with an unread-message counter
- Password recovery with a one-time code sent by email
- Deleting the own account together with all its data

**Support**

- List of clients and contracts, contract approval, correction of the contact data on a contract
- Conversation list with the last message and the number of unread messages, replies to clients, closing a ticket
  (deletes the thread)
- Managing a client's equipment status (`ONLINE` / `OFFLINE` / `PENDING`)
- Viewing a client's payment history
- Editing the own profile and password

**Admin**

- Everything Support can do
- Creating support accounts, deleting client and support accounts (admin accounts are protected)
- Running monthly billing manually

**Across the board**

- Automatic daily tariff charging; debt (`DEBT`) and its automatic repayment after a top-up
- Real payments are credited only after the bank confirms them on a signed server-to-server callback; a repeated
  callback changes nothing
- Every error is returned as `application/problem+json` (RFC 9457), with `fieldErrors` for validation errors
- The recovery email is sent in the background (`@Async`) over SMTP or, where SMTP ports are blocked (Render free), over
  the EmailJS HTTPS API; an unreachable mail server never blocks a request
- Swagger UI with an Authorize button
- A ready Docker image (pushed to GitHub Container Registry by `push-image.sh`) and a Render Blueprint for deployment

## Tech Stack

| Technology                                                                                    |         Version          | Purpose                                                        |
|-----------------------------------------------------------------------------------------------|:------------------------:|----------------------------------------------------------------|
| [Java](https://openjdk.org/)                                                                  |    25 (JDK 25.0.4.1)     | Language and runtime                                           |
| [Spring Boot](https://spring.io/projects/spring-boot)                                         |          4.1.2           | Application framework, dependency management                   |
| [Spring Framework](https://spring.io/projects/spring-framework)                               |          7.0.10          | Web MVC, transactions, scheduling, mail                        |
| [Spring Security](https://spring.io/projects/spring-security)                                 |          7.1.2           | Resource Server (JWT), OAuth2 Client (Google), `@PreAuthorize` |
| [Spring Data JPA](https://spring.io/projects/spring-data-jpa)                                 |          4.1.2           | Repositories                                                   |
| [Hibernate ORM](https://hibernate.org/orm/)                                                   |       7.4.13.Final       | JPA provider; the schema is only validated                     |
| [Hibernate Validator](https://hibernate.org/validator/)                                       |       9.1.5.Final        | Request body validation (`@Valid` + records)                   |
| [Flyway](https://flywaydb.org/)                                                               |          12.4.0          | Database schema migrations                                     |
| [PostgreSQL](https://www.postgresql.org/)                                                     | 18 (image `postgres:18`) | Database                                                       |
| [PostgreSQL JDBC driver](https://jdbc.postgresql.org/)                                        |         42.7.14          | Database connection                                            |
| [HikariCP](https://github.com/brettwooldridge/HikariCP)                                       |          7.0.2           | Connection pool                                                |
| [Apache Tomcat](https://tomcat.apache.org/) (embedded)                                        |         11.0.27          | Web server                                                     |
| [Jackson](https://github.com/FasterXML/jackson)                                               |          3.1.7           | JSON serialization                                             |
| [Nimbus JOSE + JWT](https://connect2id.com/products/nimbus-jose-jwt)                          |          10.9.1          | Signing and verifying JWT                                      |
| [springdoc-openapi](https://springdoc.org/)                                                   |          3.0.0           | OpenAPI 3 spec and Swagger UI (Swagger UI 5.30.1)              |
| [Spring Mail](https://docs.spring.io/spring-framework/reference/integration/email.html)       |     managed by Boot      | HTML emails with the recovery code                             |
| [Lombok](https://projectlombok.org/)                                                          |         1.18.48          | Boilerplate reduction                                          |
| [Log4j2](https://logging.apache.org/log4j/2.x/)                                               |          2.25.5          | Logging (Logback is excluded)                                  |
| [dotenv-java](https://github.com/cdimascio/dotenv-java)                                       |          3.2.0           | Loading `.env` and `JWT.env`                                   |
| [Docker Compose](https://docs.docker.com/compose/)                                            |            —             | PostgreSQL for development (started automatically)             |
| [Docker](https://www.docker.com/) (`eclipse-temurin:25-jdk` / `25-jre`)                       |            —             | Two-stage production image (see [Deployment](#deployment))     |
| [Render](https://render.com/) + [Neon](https://neon.com/)                                     |            —             | Hosting of the API and of the PostgreSQL database (free tiers) |
| [LiqPay](https://www.liqpay.ua/) (Privat24)                                                   |      API version 3       | Real card payments on the bank's page                          |
| [JUnit Jupiter](https://junit.org/) + [Testcontainers](https://testcontainers.com/) + MockMvc |     managed by Boot      | Integration tests against a real PostgreSQL                    |
| [Maven](https://maven.apache.org/) via the Maven Wrapper                                      |  3.10.0 (wrapper 3.3.4)  | Build tool, no local install needed                            |
| [spring-boot-maven-plugin](https://docs.spring.io/spring-boot/maven-plugin/)                  |          4.1.2           | Run and package; sets `-Duser.timezone=UTC`                    |
| maven-compiler-plugin, maven-surefire-plugin                                                  |  managed by Boot parent  | Compilation (with Lombok) and test runs                        |

Libraries without their own number are pinned by the Spring Boot 4.1.2 parent. To list every exact version run
`./mvnw dependency:tree` (libraries) or `./mvnw help:effective-pom` (plugins).

## Architecture

A single monolith with no external services except PostgreSQL, (optionally) an SMTP server and (optionally) LiqPay. The
browser talks to the API directly; the server keeps no sessions — every request is authenticated by its JWT.

### Layers

```
HTTP → web (controllers) → service (business logic) → repository (JPA) → PostgreSQL
            ↑                          ↑
       dto (records)             entity + error
```

- **`web`** — thin controllers: input validation, roles via `@PreAuthorize`, a call to a service. The user id always
  comes from the JWT, never from the request body.
- **`service`** — all business logic and transactions.
- **`repository`** — Spring Data; row locking of the user (`SELECT … FOR UPDATE`) when the balance or a counter changes.
- **`entity` / `dto`** — database entities are kept apart from public responses (`password_hash` never leaves the
  server; the response only says `hasPassword`).
- **`error`** — domain exceptions and a single `GlobalExceptionHandler`.

### Design Patterns

- **Strategy** — `PaymentGateway` (`MockPaymentGateway` for the instant top-up) and `PasswordResetMailer`
  (`SmtpPasswordResetMailer` / `EmailJsPasswordResetMailer` / `LoggingPasswordResetMailer`, chosen by `MAIL_ENABLED` and
  `MAIL_PROVIDER`).
- **Two-step payment with an order** — a real payment starts as a `payment_orders` row (`PENDING`) and becomes `PAID`
  only on the bank's callback. Both the mock top-up and the confirmed bank payment end in the same
  `PaymentService.credit(...)`, so there is exactly one place where money enters a balance.
- **Repository** — Spring Data repositories over the entities.
- **DTO** — requests and responses are `record`s, entities never leave the service layer.
- **Ledger** — `payments` and `charges` are append-only and never edited; the balance after each operation is stored in
  `balance_after`.
- **Idempotency** — the unique pair `(contract_id, period)` guarantees a contract is charged once per month no matter
  how many times billing runs; an order that is no longer `PENDING` ignores a repeated bank callback.

## Authentication and Roles

1. `POST /api/auth/register` or `/api/auth/login` returns a `token` (JWT, HS256) and the user's data. The token is sent
   in every request as `Authorization: Bearer <token>`. No cookie is set.
2. The token contains `sub` (user id), `role`, `email`, `iss = super-internet`, `iat` and `exp` (1 hour by default).
   The user is loaded again on every `/api/auth/me` call, so the token of a deleted account stops working at once.
3. **Sign-in with Google:** the frontend opens `/oauth2/authorization/google`. On success the browser returns to
   `FRONTEND_URL/oauth-callback#token=<JWT>`, on failure to `FRONTEND_URL/login?error=google`. `FRONTEND_URL` must
   include the frontend's base path (for the Vite dev server: `http://localhost:5173/Super-Internet`). A new Google
   account gets the `CLIENT` role and no password; an account with the same verified email is linked to the existing
   one. See [Google Sign-In Setup](#google-sign-in-setup).
4. There are two Spring Security chains: the first serves only the Google handshake (a short-lived session for `state`/
   `nonce`, destroyed right after sign-in), the second serves the whole JSON API: stateless, Bearer JWT only, deny by
   default.
5. Roles: `CLIENT`, `SUPPORT`, `ADMIN`. Permissions are checked on every controller method.

| Role    | Can do                                                                                                                                                                      |
|---------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Client  | Own profile and password, contract (submit, address, cancel), balance and top-up (mock or Privat24), payment and charge history, recurring flag, chat, own account deletion |
| Support | List users and contracts, approve and correct contracts, reply in chat and close tickets, set equipment status, read clients' payments, edit own profile and password       |
| Admin   | Everything Support can, plus creating support accounts, deleting client and support accounts, and running billing                                                           |

The first admin is created on startup from `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` (the password must be at
least 10 characters) if no such account exists yet.

## Business Rules

- **Contract.** A client has at most one contract. A new one is `PENDING`. Approval makes it `ACTIVE`, marks the
  connection as approved and sets the equipment status to `PENDING`. The first contract of a Google account (which has
  no name or phone yet) fills the empty profile fields; it never overwrites existing ones.
- **Contract changes.** A client may change only the address of their own contract. Support and Admin may correct the
  full name, phone, email and address; the status, the service type and the equipment ID are never editable.
- **Contract cancellation.** The client's contract and its charges are deleted, the connection approval and the
  equipment status are reset, and the balance is kept. The client can submit a new contract, which starts from
  `PENDING` again.
- **Profile.** Any role can change its own full name and phone (`PATCH /api/users/me`); the email, role and balance
  cannot be changed. If the client has a contract, its name and phone are updated together with the profile.
- **Password.** `PUT /api/users/me/password` creates a password for an account that has none (a Google-only account)
  or changes the existing one; changing needs the current password, a wrong one gives `400`.
- **Payments.** The amount is from 0.01 to 1,000,000.00 with at most two decimal places, the currency is UAH. The
  balance can never become negative (a database constraint). Parallel top-ups of the same client run one after another
  thanks to row locking.
- **Privat24 (LiqPay) payments.** The client asks for a checkout link, pays on the bank's page, and the balance is
  credited when the bank confirms the payment (see [Privat24 Payments Setup](#privat24-payments-setup)). The bank's
  amount and currency must equal what the server asked for, otherwise the order becomes `FAILED` and nothing is
  credited. Without the keys both endpoints answer `501`.
- **Recurring payment.** A flag the client switches on and off (`PATCH /api/payments/recurring`) without touching the
  balance. A top-up may also set it.
- **Billing.** Every `ACTIVE` or `DEBT` contract is charged once per calendar month (the full tariff price, no
  proration). It runs automatically every day at 03:00 UTC, and an admin can trigger it manually. If the balance is too
  low the contract moves to `DEBT`.
- **Debt repayment.** If a contract is in `DEBT` and the new balance after a top-up covers the tariff, the month is
  charged and the contract returns to `ACTIVE` in the same transaction as the payment.
- **Chat.** One thread per client. A support reply increases the client's `unreadMessages`; when the client opens the
  chat the counter is reset and the messages are marked as read.
- **Closing a ticket.** Support or Admin deletes the whole thread of a client and the unread counter is reset; the
  conversation disappears from the list and the client can start a new one by writing again.
- **Equipment.** The status can only be changed for a client with an approved contract; the target must be a client.
- **Account deletion.** A client deletes their own account (`DELETE /api/users/me`); an admin deletes a client or a
  support account (`DELETE /api/users/{id}`). The contract, chat thread, payments, charges and recovery codes go with
  the user. Messages written by a deleted support member stay in the clients' threads without a sender. **Admin
  accounts cannot be deleted** (`409`), so the system cannot lock itself out.
- **Password recovery.** A 6-digit code, valid for 15 minutes, single-use, only its hash is stored. The code is locked
  after 5 failed attempts. The request always returns 200, even if the email is unknown, and is throttled to once per 60
  seconds.

## API Endpoints

Base URL: `http://localhost:8080`. Everything except the rows marked "—" requires the `Authorization: Bearer <token>`
header. 38 endpoints in total.

| Method   | Endpoint                                |         Access         | Description                                                 |
|----------|-----------------------------------------|:----------------------:|-------------------------------------------------------------|
| `GET`    | `/api/health`                           |           —            | Liveness check                                              |
| `POST`   | `/api/auth/register`                    |           —            | Register a client, returns a token                          |
| `POST`   | `/api/auth/login`                       |           —            | Log in, returns a token                                     |
| `GET`    | `/api/auth/me`                          |        Any role        | Profile: balance, equipment, unread messages, `hasPassword` |
| `POST`   | `/api/auth/password-recovery/request`   |           —            | Send a recovery code by email                               |
| `POST`   | `/api/auth/password-recovery/verify`    |           —            | Check a recovery code                                       |
| `POST`   | `/api/auth/password-recovery/reset`     |           —            | Set a new password with the code, returns a token           |
| `GET`    | `/oauth2/authorization/google`          |           —            | Start the Google sign-in                                    |
| `GET`    | `/api/users`                            |     Support, Admin     | List users, filter with `?role=`                            |
| `GET`    | `/api/users/{id}`                       |     Support, Admin     | Get a user by id                                            |
| `PATCH`  | `/api/users/{id}/equipment-status`      |     Support, Admin     | Change a client's equipment status                          |
| `PATCH`  | `/api/users/me`                         |        Any role        | Change own full name and phone                              |
| `PUT`    | `/api/users/me/password`                |        Any role        | Create or change own password (`204`)                       |
| `DELETE` | `/api/users/me`                         |         Client         | Delete own account with all its data (`204`)                |
| `DELETE` | `/api/users/{id}`                       |         Admin          | Delete a client or support account, not an admin (`204`)    |
| `POST`   | `/api/admin/staff`                      |         Admin          | Create a support account                                    |
| `POST`   | `/api/contracts`                        |         Client         | Submit a contract                                           |
| `GET`    | `/api/contracts/me`                     |         Client         | My contract                                                 |
| `PATCH`  | `/api/contracts/me`                     |         Client         | Change the address of my contract                           |
| `DELETE` | `/api/contracts/me`                     |         Client         | Cancel my contract (`204`)                                  |
| `GET`    | `/api/contracts`                        |     Support, Admin     | List contracts, filter with `?status=`                      |
| `POST`   | `/api/contracts/{id}/approve`           |     Support, Admin     | Approve a contract                                          |
| `PATCH`  | `/api/contracts/{id}`                   |     Support, Admin     | Correct name, phone, email and address of a contract        |
| `POST`   | `/api/payments`                         |         Client         | Top up the balance through the mock gateway                 |
| `POST`   | `/api/payments/privat24/checkout`       |         Client         | Start a real payment, returns `{ "paymentUrl": "…" }`       |
| `POST`   | `/api/payments/privat24/callback`       | — (signed by the bank) | Bank confirmation; credits the balance                      |
| `PATCH`  | `/api/payments/recurring`               |         Client         | Switch the recurring payment on or off                      |
| `GET`    | `/api/payments/balance`                 |         Client         | My balance                                                  |
| `GET`    | `/api/payments/me`                      |         Client         | My payment history                                          |
| `GET`    | `/api/payments?userId=`                 |     Support, Admin     | A client's payment history                                  |
| `GET`    | `/api/billing/charges`                  |         Client         | My tariff charges                                           |
| `POST`   | `/api/billing/run`                      |         Admin          | Run billing for the current month                           |
| `POST`   | `/api/chat/messages`                    |         Client         | Write to support                                            |
| `GET`    | `/api/chat/messages`                    |         Client         | My conversation (resets the unread counter)                 |
| `GET`    | `/api/chat/conversations`               |     Support, Admin     | Conversations with the last message and unread counts       |
| `GET`    | `/api/chat/clients/{clientId}/messages` |     Support, Admin     | A client's conversation                                     |
| `POST`   | `/api/chat/clients/{clientId}/messages` |     Support, Admin     | Reply to a client                                           |
| `DELETE` | `/api/chat/clients/{clientId}/messages` |     Support, Admin     | Close the ticket: delete the thread (`204`)                 |

Registration validation rules: the email must use `gmail`, `ukr`, `yahoo`, `outlook` or `meta` with a `.com`, `.ua` or
`.net` domain; the phone must look like `+380XXXXXXXXX`; the full name is three capitalized Ukrainian words; the
password is 6–72 characters with a digit and an uppercase letter. The same name, phone and password rules apply to the
profile and the password endpoints.

Status codes: `400` validation error, wrong current password or a bank callback with a bad signature, `401` missing or
invalid token, `402` payment declined by the gateway, `403` not enough permissions, `404` not found, `409` state
conflict (the contract already exists, the equipment is not assigned yet, an admin account cannot be deleted), `501`
Privat24 payments are not configured.

## Database and Migrations

The schema is managed by Flyway; Hibernate only validates it (`ddl-auto = validate`). Never edit a migration that has
already been applied — add a new one (`V10__…`).

| Migration                             | What it creates                                                                                               |
|---------------------------------------|---------------------------------------------------------------------------------------------------------------|
| `V1__init.sql`                        | Baseline (empty) version                                                                                      |
| `V2__create_users.sql`                | `users`: accounts, roles, balance, equipment, unread counter, Google id                                       |
| `V3__create_contracts.sql`            | `contracts`: contracts (one per client), statuses, equipment IDs                                              |
| `V4__create_chat_messages.sql`        | `chat_messages`: client ↔ support conversation                                                                |
| `V5__create_payments.sql`             | `payments`: top-up ledger; `CHECK (balance >= 0)` on `users`                                                  |
| `V6__create_charges.sql`              | `charges`: charge ledger, `UNIQUE (contract_id, period)`                                                      |
| `V7__create_password_reset_codes.sql` | `password_reset_codes`: hashes of recovery codes, one active code per user                                    |
| `V8__cascade_ledgers.sql`             | `ON DELETE CASCADE` on the foreign keys of `payments` and `charges` (needed to delete accounts and contracts) |
| `V9__create_payment_orders.sql`       | `payment_orders`: Privat24 payments in progress (`PENDING` / `PAID` / `FAILED`)                               |

The development database comes from `compose.yaml` (PostgreSQL 18, host port `5433`, development-only credentials).
Spring Boot starts it automatically and points the datasource at it. On a server the database comes from
`SPRING_DATASOURCE_*` instead (see [Deployment](#deployment)).

## Getting Started

Requirements: **JDK 25** and **Docker** (for PostgreSQL). There is no need to install Maven: the wrapper downloads Maven
3.10.0 on the first run.

```bash
git clone https://github.com/VSCRM/Super-Internet_backend.git
cd Super-Internet_backend
```

1. Create `JWT.env` in the project root:

   ```
   JWT_SECRET=<a long random string, at least 32 characters>
   ```

   Generate one with `openssl rand -hex 32`.

2. Create `.env` in the project root using the template from [Environment Variables](#environment-variables). The
   `LIQPAY_*` lines can stay empty: then only the mock top-up works (see
   [Privat24 Payments Setup](#privat24-payments-setup)).

3. Run the application. PostgreSQL starts automatically from `compose.yaml` (Spring Boot Docker Compose support) and the
   Flyway migrations run by themselves:

   ```bash
   ./mvnw spring-boot:run
   ```

   On Windows: `mvnw.cmd spring-boot:run`.

4. Open Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html).

**First sign-in:** `POST /api/auth/login` with `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` from `.env`. Copy
the `token`, press **Authorize** in Swagger UI and paste it **without the word `Bearer`**. To check another role, press
Authorize → Logout and paste a different token.

To run the whole portal, start the [frontend](https://github.com/VSCRM/Super-Internet) next to it
([Frontend Integration](#frontend-integration)).

## Environment Variables

All values come from `.env` and `JWT.env`. A real environment variable always wins over the file. Most keys have **no
default values**: if one is missing the application refuses to start and names the missing key. The exceptions are
`PORT` and the `LIQPAY_*` keys, which are optional.

| Variable                                               | Purpose                                                                                                 | Example                                                  |
|--------------------------------------------------------|---------------------------------------------------------------------------------------------------------|----------------------------------------------------------|
| `JWT_SECRET` (in `JWT.env`)                            | Secret that signs the tokens                                                                            | `openssl rand -hex 32`                                   |
| `FRONTEND_URL`                                         | Frontend address (**with its base path**): the Google sign-in and the bank return there                 | `http://localhost:5173/Super-Internet`                   |
| `CORS_ALLOWED_ORIGINS`                                 | Allowed frontend origins (scheme + host + port only), comma-separated                                   | `http://localhost:5173`                                  |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`             | OAuth client from Google Cloud Console                                                                  | —                                                        |
| `BOOTSTRAP_ADMIN_EMAIL`                                | Email of the first admin                                                                                | `admin@gmail.com`                                        |
| `BOOTSTRAP_ADMIN_PASSWORD`                             | Password of the first admin (at least 10 characters)                                                    | —                                                        |
| `BILLING_PRICE_INTERNET`                               | Monthly price of the "Internet" tariff in UAH, greater than 0                                           | `250.00`                                                 |
| `BILLING_PRICE_INTERNET_TV`                            | Monthly price of the "Internet + TV" tariff in UAH, greater than 0                                      | `350.00`                                                 |
| `MAIL_ENABLED`                                         | `true` sends real emails, `false` only writes the code to the log (default `false`)                     | `true`                                                   |
| `MAIL_PROVIDER`                                        | `smtp` (default) or `emailjs`: email over HTTPS, needed where SMTP ports are blocked (Render free)      | `emailjs`                                                |
| `EMAILJS_SERVICE_ID`, `EMAILJS_TEMPLATE_ID`            | EmailJS service and template (only for `MAIL_PROVIDER=emailjs`)                                         | `service_xxxxxxx`, `template_xxxxxxx`                    |
| `EMAILJS_PUBLIC_KEY`, `EMAILJS_PRIVATE_KEY`            | EmailJS keys, Account → General (only for `MAIL_PROVIDER=emailjs`); the private key stays on the server | —                                                        |
| `MAIL_FROM`                                            | Sender address (SMTP only; with EmailJS the sender is set in the EmailJS service)                       | `you@gmail.com`                                          |
| `MAIL_HOST`, `MAIL_PORT`                               | SMTP server (only for `MAIL_PROVIDER=smtp`; every `MAIL_*` variable has a default)                      | `smtp.gmail.com`, `587`                                  |
| `MAIL_USERNAME`, `MAIL_PASSWORD`                       | SMTP login and password (an App Password for Gmail)                                                     | —                                                        |
| `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`                      | `true` or `false`                                                                                       | `true`                                                   |
| `SWAGGER_ENABLED`                                      | `true`/`false`: Swagger UI and `/v3/api-docs`. Use `false` on a server                                  | `true`                                                   |
| `PORT` *(optional)*                                    | HTTP port; hosting platforms set it themselves, default `8080`                                          | `8080`                                                   |
| `LIQPAY_PUBLIC_KEY`, `LIQPAY_PRIVATE_KEY` *(optional)* | LiqPay keys. Empty = real payments are off (`501`)                                                      | —                                                        |
| `LIQPAY_SANDBOX` *(optional)*                          | `true` = test payments with no real money (default). `false` only with production keys                  | `true`                                                   |
| `LIQPAY_CALLBACK_URL` *(optional)*                     | Public **https** address of `POST /api/payments/privat24/callback`; the bank must reach it              | `https://api.example.com/api/payments/privat24/callback` |

Only on a server (see [Deployment](#deployment)): `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD` (the database instead of `compose.yaml`), `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE`,
`SPRING_DOCKER_COMPOSE_ENABLED=false`, `SERVER_FORWARD_HEADERS_STRATEGY=native`. The Docker image already sets the last
two.

The `.env` template:

```
# =====================================================================
# SERVER
# FRONTEND_URL: where the browser returns after the Google sign-in and
#   after paying on the bank page. It must include the frontend base path.
# CORS_ALLOWED_ORIGINS: origins only, no path.
# =====================================================================
FRONTEND_URL=http://localhost:5173/Super-Internet
CORS_ALLOWED_ORIGINS=http://localhost:5173

# =====================================================================
# GOOGLE OAUTH2
# Credentials of the OAuth client from Google Cloud Console
# =====================================================================
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=

# =====================================================================
# FIRST ADMIN
# Created once at startup if no account with this email exists.
# Changing the password here later does NOT update an existing admin.
# =====================================================================
BOOTSTRAP_ADMIN_EMAIL=admin@gmail.com
BOOTSTRAP_ADMIN_PASSWORD=

# =====================================================================
# BILLING
# Monthly tariff prices in UAH, must be greater than 0.
# Keep them equal to VITE_PRICE_* in the frontend.
# =====================================================================
BILLING_PRICE_INTERNET=250.00
BILLING_PRICE_INTERNET_TV=350.00

# =====================================================================
# MAIL (password recovery emails)
# MAIL_ENABLED=false: nothing is sent, the code is written to the log
# MAIL_ENABLED=true: real emails, MAIL_PROVIDER chooses how they are delivered:
#   emailjs = EmailJS HTTPS API (works on Render free, where SMTP ports are blocked)
#   smtp    = SMTP server (MAIL_HOST, MAIL_PORT, ... below; works locally)
# =====================================================================
MAIL_ENABLED=true
MAIL_PROVIDER=emailjs

# EmailJS (MAIL_PROVIDER=emailjs). The sender is set in the EmailJS service, MAIL_FROM is not used.
# The private key is in EmailJS: Account -> General -> API keys. Keep it secret.
# Account -> Security must allow API calls from non-browser applications.
EMAILJS_SERVICE_ID=
EMAILJS_TEMPLATE_ID=
EMAILJS_PUBLIC_KEY=
EMAILJS_PRIVATE_KEY=

# SMTP (MAIL_PROVIDER=smtp only). Gmail: use an App Password, not the account password
# MAIL_FROM=your_account@gmail.com
# MAIL_HOST=smtp.gmail.com
# MAIL_PORT=587
# MAIL_USERNAME=your_account@gmail.com
# MAIL_PASSWORD=
# MAIL_SMTP_AUTH=true
# MAIL_STARTTLS=true

# =====================================================================
# SWAGGER
# true: Swagger UI and /v3/api-docs are available, false: both are off
# =====================================================================
SWAGGER_ENABLED=true

# =====================================================================
# PRIVAT24 PAYMENTS (LiqPay), optional
# Leave the keys empty to keep only the mock top-up.
# LIQPAY_CALLBACK_URL must be a public https address of
#   /api/payments/privat24/callback (locally: an ngrok-like tunnel).
# =====================================================================
LIQPAY_PUBLIC_KEY=
LIQPAY_PRIVATE_KEY=
LIQPAY_SANDBOX=true
LIQPAY_CALLBACK_URL=
```

Write comments only on their own lines, never after a value: `dotenv` treats a trailing comment as part of the value.

## Google Sign-In Setup

1. In [Google Cloud Console](https://console.cloud.google.com/apis/credentials) create an **OAuth client ID** of type *
   *Web application**.
2. Add this **Authorized redirect URI** (Spring Security's default callback of this backend):

   ```
   http://localhost:8080/login/oauth2/code/google
   ```

3. Copy the client id and secret into `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in `.env`.
4. Start the sign-in from a browser at `http://localhost:8080/oauth2/authorization/google`. After a successful sign-in
   you are redirected to `FRONTEND_URL/oauth-callback#token=<JWT>`.

The token travels in the URL fragment (`#…`), which browsers never send to a server. The frontend has to read it, store
it and send it as a Bearer header (see [Frontend Integration](#frontend-integration)).

## Mail Setup

The recovery email is sent in the background (`@Async`), so a slow or unreachable mail server never holds a request or a
database connection. `MAIL_PROVIDER` chooses the delivery:

- **`smtp`** (default): `SmtpPasswordResetMailer` sends an HTML email styled like the portal (template
  `src/main/resources/mail/password-reset.html`) with a plain-text copy. Connect and read timeouts are 10 seconds.
- **`emailjs`**: `EmailJsPasswordResetMailer` calls the EmailJS REST API over HTTPS (port 443). Use it where SMTP
  ports are blocked, for example on Render free. The letter is the EmailJS template; it gets `to_email`, `to_name`,
  `passcode` and `time`. In EmailJS take the Service ID, Template ID, Public Key and Private Key (Account → General) and
  allow API calls from non-browser applications in Account → Security.

- **Gmail.** Turn on 2-Step Verification in your Google account, create an App Password
  at [myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords) and paste it (without spaces) into
  `MAIL_PASSWORD`. The regular account password will not work.
- **Local testing without real emails.** Run [Mailpit](https://mailpit.axllent.org) (
  `docker run -p 1025:1025 -p 8025:8025 axllent/mailpit`), set `MAIL_HOST=localhost`, `MAIL_PORT=1025`,
  `MAIL_SMTP_AUTH=false`, `MAIL_STARTTLS=false` and open [http://localhost:8025](http://localhost:8025) — every email
  shows up there.
- **No mail at all.** `MAIL_ENABLED=false`: the code is written to the application console (development only).

Sending errors go to the log while the `request` response is always `200`, so look for them in the console
(`Could not send the recovery email`). With `emailjs` the application refuses to start if any `EMAILJS_*` value is
missing.

## Privat24 Payments Setup

Besides the instant mock top-up (`POST /api/payments`) the backend can take real card payments through
[LiqPay](https://www.liqpay.ua/), the gateway of PrivatBank (Privat24). The card is typed on the bank's page, so card
data never reaches this server.

**How a payment goes**

```
Client ─ POST /api/payments/privat24/checkout {amount, recurring} ─▶ Backend
       ◀─ { "paymentUrl": "https://www.liqpay.ua/api/3/checkout/?data=…&signature=…" } ─ (order saved as PENDING)

Client ─ opens paymentUrl ─▶ LiqPay page: the client pays
LiqPay ─ POST /api/payments/privat24/callback  data=…&signature=… (server to server) ─▶ Backend
       Backend: checks the signature, the amount and the currency, then credits the balance (order PAID)
LiqPay ─ sends the browser back to FRONTEND_URL
```

1. `checkout` saves a `payment_orders` row, builds the LiqPay request (`data` = Base64 JSON, `signature` =
   `base64(sha1(private_key + data + private_key))`) and answers with the link. The balance is **not** changed yet.
2. The bank calls `callback` (`application/x-www-form-urlencoded`: `data`, `signature`). It has no JWT, so the signature
   is checked first, in constant time. A wrong signature gives `400` and credits nothing.
3. The order is read under a row lock. `success` (or `sandbox`, only while `LIQPAY_SANDBOX=true`) credits the balance
   through `PaymentService.credit` (ledger gateway `PRIVATBANK`, transaction `LIQPAY-<payment_id>`) and applies the
   `recurring` choice. `failure` / `error` mark the order `FAILED`. Any other status keeps it `PENDING` until the next
   callback. A repeated callback of a finished order and a callback for an unknown order change nothing (answer `200`,
   so the bank stops retrying).
4. If the bank's amount or currency differs from the order, the order becomes `FAILED` and nothing is credited.

**Setup**

1. Get the keys in your LiqPay merchant account (liqpay.ua → your company → API). For tests use the sandbox keys.
2. The bank must be able to reach the callback, so it needs a **public https address**. Locally use a tunnel
   (for example `ngrok http 8080`) and copy its https address. A tunnel's address usually changes on every start, so
   update `LIQPAY_CALLBACK_URL` and restart the backend each time.
3. Fill in `.env`:

   ```
   LIQPAY_PUBLIC_KEY=<public key>
   LIQPAY_PRIVATE_KEY=<private key>
   LIQPAY_SANDBOX=true
   LIQPAY_CALLBACK_URL=https://<your-tunnel>/api/payments/privat24/callback
   FRONTEND_URL=http://localhost:5173/Super-Internet
   ```

4. Restart the backend (`.env` is read on startup). In the frontend set `VITE_PAYMENT_MODE=real`.

If any of the three values (public key, private key, callback URL) is empty, both Privat24 endpoints answer `501`. For
real money set `LIQPAY_SANDBOX=false` together with the production keys and a permanent https address. Keep the private
key only in `.env` / the server environment.

**Checking it:** the log shows `Privat24 payment <id> of <amount> UAH started …` and, after the bank's callback,
`Payment LIQPAY-<id> of <amount> UAH credited …`. Paid but no balance usually means the callback did not arrive
(stale tunnel address) or the amount did not match (look for `Not credited` in the log).

## Testing

```bash
./mvnw test
```

Docker must be running: the tests use a real PostgreSQL through Testcontainers. The tests also read `.env` (
see [Environment Variables](#environment-variables)), so create it first: `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`,
`GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` must be present. Most integration tests run inside a transaction that is
rolled back, so the database stays clean.

At the time of writing the suite has **186 `@Test` methods in 34 test classes** (all of them need Docker except the 9 in
`JwtServiceTest`, `SmtpPasswordResetMailerTest` and `EmailJsPasswordResetMailerTest`). Covered areas:

| Area                        | Tests | What is checked                                                                                                                                                                  |
|-----------------------------|:-----:|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Authentication and access   |  43   | Registration, login, roles and denials (`401`/`403`), JWT, the Google OAuth flow, linking by email, the first admin, creating and changing a password                            |
| Profile                     |  11   | Editing name and phone (any role), email/role/balance are untouchable, profile ↔ contract synchronization                                                                        |
| Contracts                   |  26   | Submitting, approval, one contract per client, address change, staff correction, cancellation with its charges                                                                   |
| Payments (mock gateway)     |  15   | Top-up, amount validation, gateway decline (balance and ledger stay unchanged), user isolation, recurring on/off                                                                 |
| Privat24 (LiqPay)           |  15   | Signed checkout link, pending order, crediting on callback, idempotent repeats, wrong signature, wrong amount, failed and non-final statuses, sandbox status, `501` without keys |
| Billing                     |  10   | Charging, idempotency, moving to debt, debt repayment on top-up, tariff prices                                                                                                   |
| Chat                        |  24   | Thread isolation, the unread counter, the conversation list, closing a ticket, writing again after closing                                                                       |
| Password recovery and email |  14   | The full flow, single use, lock after 5 attempts, expiry, the cooldown, HTML and text parts of the email (SMTP), the EmailJS request and the swallowed provider error            |
| Equipment                   |   7   | Status transitions, permissions, rejection for clients without a contract                                                                                                        |
| Account deletion            |   8   | Own deletion with all data, a deleted account's token, admin deletion, protected admins, staff messages kept                                                                     |
| Repositories                |   5   | Queries and the row lock of `UserRepository`                                                                                                                                     |
| API documentation           |   5   | The Bearer scheme, locks only on protected operations, tags and summaries                                                                                                        |
| Health and context          |   3   | `/api/health` and the application context starting                                                                                                                               |

## API Documentation

The interactive documentation is Swagger UI at `/swagger-ui.html`; the OpenAPI 3 spec is at `/v3/api-docs`. Everything
is generated from the code: tags, summaries and lock icons are configured in one class, `OpenApiConfig`. The lock is
only on protected operations, so Swagger UI does not send a token to login, registration and password recovery. The
token is kept in the browser between page reloads (`persist-authorization`); when it expires press Authorize → Logout
and paste a new one.

## Deployment

The repository contains a `Dockerfile`, the `push-image.sh` and `pack-release.sh` scripts and a `render.yaml` (
a [Render](https://render.com/)
Blueprint) that run the API on a free server with a free [Neon](https://neon.com/) PostgreSQL database. The frontend
stays on GitHub Pages. Render can either build the image from this repository (Blueprint) or run the ready image from
GitHub Container Registry (see below).

**Docker image.** Two stages: the first builds the jar with JDK 25 (dependencies are cached in their own layer, tests
are skipped because they need Docker), the second runs it on a JRE as a non-root user. The image sets
`SPRING_DOCKER_COMPOSE_ENABLED=false` (the database comes from `SPRING_DATASOURCE_*`, not from `compose.yaml`),
`SERVER_FORWARD_HEADERS_STRATEGY=native` (so the Google sign-in builds `https` redirect addresses behind the platform's
proxy) and JVM options that fit a 512 MB instance.

```bash
docker build -t super-internet-backend .
docker run -p 8080:8080 --env-file .env --env-file JWT.env \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://<host>/<db>?sslmode=require \
  -e SPRING_DATASOURCE_USERNAME=<user> -e SPRING_DATASOURCE_PASSWORD=<password> \
  super-internet-backend
```

**Ready image in GitHub Container Registry.** `push-image.sh` builds the image for `linux/amd64` (what Render runs),
checks that no `.env` is inside it and pushes it to `ghcr.io/<owner>/super-internet-backend:<version>`; the
`org.opencontainers.image.source` label in the `Dockerfile` links
the package to this repository. The image holds
no secrets: all values come from environment variables when the container starts, so the same image runs locally
(`docker run --env-file .env ...`) and on Render.

```bash
export GHCR_TOKEN=<GitHub token with write:packages>   # once per shell
chmod +x push-image.sh
./push-image.sh 1.0.1
```

Make the package public once (GitHub → Packages → the package → Package settings → Change visibility). In Render create
a **Web Service → Existing Image** with `ghcr.io/<owner>/super-internet-backend:1.0.1` and paste the whole `.env` in
**Environment → Add from .env**. The variables are stored once and survive every deploy. For a new version push a new
tag, change the tag in the service settings and press **Manual Deploy** (Render does not watch a registry). A ready
image
deploys faster than a build, but a free instance still sleeps after inactivity and starts slowly.

**Archives for a GitHub Release.** `pack-release.sh` builds the files to attach to a release in `release-assets/`: the
source archive (committed files only, taken from the tag `v<version>` when it exists), the Docker image as a `.tar.gz`
(for `docker load`) and `SHA256SUMS.txt`. The script also checks that no `.env` is inside the image.

```bash
chmod +x pack-release.sh
./pack-release.sh 1.0.0
# load the image later:
docker load -i release-assets/super-internet-backend-1.0.0-docker-image.tar.gz
```

**Render + Neon**

1. In Neon create a project (use the same region as Render, `render.yaml` says Frankfurt) and take the **direct**
   connection host, not the `-pooler` one: Flyway needs a normal connection.
2. In Render choose **New + → Blueprint** and pick this repository. The variables marked `sync: false` in `render.yaml`
   are asked in the dashboard: `SPRING_DATASOURCE_URL` (`jdbc:postgresql://<host>/<database>?sslmode=require`),
   `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`,
   `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`, `EMAILJS_SERVICE_ID`, `EMAILJS_TEMPLATE_ID`,
   `EMAILJS_PUBLIC_KEY`,
   `EMAILJS_PRIVATE_KEY`, `LIQPAY_PUBLIC_KEY`, `LIQPAY_PRIVATE_KEY`, `LIQPAY_CALLBACK_URL`. `JWT_SECRET` is generated by
   Render.
3. Already preset in `render.yaml`: `SWAGGER_ENABLED=false`, `CORS_ALLOWED_ORIGINS=https://vscrm.github.io`,
   `FRONTEND_URL=https://vscrm.github.io/Super-Internet`, the tariff prices, `MAIL_ENABLED=false` (the recovery code is
   only written to the log; for real emails set `true` and, because Render free blocks SMTP, `MAIL_PROVIDER=emailjs`
   with
   the `EMAILJS_*` keys), `LIQPAY_SANDBOX=true`, a database pool of
   5 connections and the health check `/api/health`.
4. After the first deploy, with the address Render gave you (`https://<service>.onrender.com`):
    - add `https://<service>.onrender.com/login/oauth2/code/google` to the **Authorized redirect URIs** of the Google
      OAuth client;
    - set `LIQPAY_CALLBACK_URL=https://<service>.onrender.com/api/payments/privat24/callback`;
    - build the frontend with `VITE_API_BASE_URL=https://<service>.onrender.com/api` and
      `VITE_BACKEND_ORIGIN=https://<service>.onrender.com`: GitHub Pages has no proxy, so the browser calls the API
      directly (that is why CORS lists the Pages origin).

---

## Project Structure

The complete file tree without `target/`, `.idea/`, `release-assets/`, `HELP.md`, `.env` and `JWT.env`, which are either
build output or
exist only locally and never reach the repository (see `.gitignore`).

```
Super-Internet_backend/
├── .mvn/
│   └── wrapper/
│       └── maven-wrapper.properties
├── src/
│   ├── main/
│   │   ├── java/net/superinternet/backend/
│   │   │   ├── config/
│   │   │   │   ├── AdminBootstrap.java                   # Creates the first admin from .env
│   │   │   │   ├── EnvFileLoader.java                    # Reads JWT.env and .env into system properties
│   │   │   │   ├── JwtConfig.java                        # JWT encoder and decoder
│   │   │   │   ├── JwtProperties.java                    # app.jwt.* (secret, lifetime, issuer)
│   │   │   │   ├── OpenApiConfig.java                    # Swagger: tags, summaries, Bearer locks
│   │   │   │   ├── PasswordConfig.java                   # BCrypt
│   │   │   │   ├── SchedulingConfig.java                 # Enables @Scheduled (billing) and @Async (emails)
│   │   │   │   └── SecurityConfig.java                   # Two chains: Google OAuth2 and the JSON API; CORS
│   │   │   ├── dto/
│   │   │   │   ├── AuthResponse.java
│   │   │   │   ├── BalanceResponse.java
│   │   │   │   ├── BillingSummary.java
│   │   │   │   ├── ChargeResponse.java
│   │   │   │   ├── CheckoutResponse.java                 # Link of the bank payment page
│   │   │   │   ├── ContractResponse.java
│   │   │   │   ├── ConversationResponse.java
│   │   │   │   ├── CreateContractRequest.java
│   │   │   │   ├── EquipmentStatusRequest.java
│   │   │   │   ├── LoginRequest.java
│   │   │   │   ├── MessageResponse.java
│   │   │   │   ├── PaymentResponse.java
│   │   │   │   ├── RecoveryRequest.java
│   │   │   │   ├── RecurringRequest.java                 # Recurring payment on/off
│   │   │   │   ├── RegisterRequest.java
│   │   │   │   ├── ResetPasswordRequest.java
│   │   │   │   ├── SendMessageRequest.java
│   │   │   │   ├── SetPasswordRequest.java               # Create or change the password
│   │   │   │   ├── TopUpRequest.java
│   │   │   │   ├── UpdateAddressRequest.java             # Client changes the contract address
│   │   │   │   ├── UpdateContractRequest.java            # Staff corrects the contact data of a contract
│   │   │   │   ├── UpdateProfileRequest.java             # Full name and phone
│   │   │   │   ├── UserResponse.java                     # Includes hasPassword
│   │   │   │   └── VerifyCodeRequest.java
│   │   │   ├── entity/
│   │   │   │   ├── Charge.java                           # Tariff charge ledger
│   │   │   │   ├── ChatMessage.java
│   │   │   │   ├── Contract.java
│   │   │   │   ├── ContractStatus.java                   # PENDING / ACTIVE / DEBT
│   │   │   │   ├── EquipmentStatus.java                  # ONLINE / OFFLINE / PENDING
│   │   │   │   ├── GatewayType.java                      # MOCK / PRIVATBANK
│   │   │   │   ├── PasswordResetCode.java
│   │   │   │   ├── Payment.java                          # Top-up ledger
│   │   │   │   ├── PaymentOrder.java                     # A started Privat24 payment, waiting for the bank
│   │   │   │   ├── PaymentOrderStatus.java               # PENDING / PAID / FAILED
│   │   │   │   ├── Role.java                             # CLIENT / SUPPORT / ADMIN
│   │   │   │   ├── SenderRole.java                       # CLIENT / SUPPORT in the chat
│   │   │   │   ├── ServiceType.java                      # INTERNET / INTERNET_TV
│   │   │   │   └── User.java
│   │   │   ├── error/
│   │   │   │   ├── ContractAlreadyExistsException.java
│   │   │   │   ├── ContractNotFoundException.java
│   │   │   │   ├── DuplicateEmailException.java
│   │   │   │   ├── EquipmentNotAssignedException.java
│   │   │   │   ├── GlobalExceptionHandler.java           # One place that maps errors to ProblemDetail
│   │   │   │   ├── InvalidContractStateException.java
│   │   │   │   ├── InvalidCredentialsException.java
│   │   │   │   ├── InvalidPaymentCallbackException.java  # Wrong signature or broken body of a bank callback
│   │   │   │   ├── InvalidRecoveryCodeException.java
│   │   │   │   ├── PaymentDeclinedException.java
│   │   │   │   ├── PaymentNotConfiguredException.java    # Privat24 keys are not set (501)
│   │   │   │   ├── ProtectedAccountException.java        # Admin accounts cannot be deleted (409)
│   │   │   │   ├── UserNotFoundException.java
│   │   │   │   └── WrongPasswordException.java           # Current password is wrong (400)
│   │   │   ├── repository/
│   │   │   │   ├── ChargeRepository.java
│   │   │   │   ├── ChatMessageRepository.java            # Conversation list, mark as read, close a thread
│   │   │   │   ├── ContractRepository.java
│   │   │   │   ├── PasswordResetCodeRepository.java
│   │   │   │   ├── PaymentOrderRepository.java           # Row lock on an order while a callback is processed
│   │   │   │   ├── PaymentRepository.java
│   │   │   │   └── UserRepository.java                   # Row lock for balance changes
│   │   │   ├── security/
│   │   │   │   ├── ApiSecurityHandlers.java              # 401 and 403 as JSON
│   │   │   │   ├── GoogleLoginSuccessHandler.java        # Redirects to the frontend with a token
│   │   │   │   ├── JwtService.java                       # Issues tokens
│   │   │   │   └── SecretGenerator.java
│   │   │   ├── service/
│   │   │   │   ├── AuthService.java
│   │   │   │   ├── BillingOutcome.java
│   │   │   │   ├── BillingService.java                   # Batch run and the daily schedule
│   │   │   │   ├── ChatService.java
│   │   │   │   ├── ContractBiller.java                   # Charges one contract in its own transaction
│   │   │   │   ├── ContractService.java
│   │   │   │   ├── EmailJsPasswordResetMailer.java       # Recovery email over the EmailJS HTTPS API
│   │   │   │   ├── GatewayReceipt.java
│   │   │   │   ├── GoogleAccountService.java
│   │   │   │   ├── LoggingPasswordResetMailer.java       # Development mode: the code goes to the log
│   │   │   │   ├── MockPaymentGateway.java
│   │   │   │   ├── PasswordRecoveryService.java
│   │   │   │   ├── PasswordResetMailer.java
│   │   │   │   ├── PaymentGateway.java
│   │   │   │   ├── PaymentService.java                   # Top-up, credit(), recurring flag, history
│   │   │   │   ├── Privat24Service.java                  # Real payment: signed checkout link and bank callback
│   │   │   │   ├── SmtpPasswordResetMailer.java          # HTML email over SMTP (async)
│   │   │   │   ├── Tariffs.java                          # Tariff prices from .env
│   │   │   │   └── UserService.java                      # Users, profile, password, deletion
│   │   │   ├── web/
│   │   │   │   ├── AdminController.java
│   │   │   │   ├── AuthController.java
│   │   │   │   ├── BillingController.java
│   │   │   │   ├── ChatController.java
│   │   │   │   ├── ContractController.java
│   │   │   │   ├── HealthController.java
│   │   │   │   ├── PasswordRecoveryController.java
│   │   │   │   ├── PaymentController.java                # Top-up, Privat24 checkout and callback, recurring, history
│   │   │   │   └── UserController.java
│   │   │   └── BackendApplication.java                   # Entry point
│   │   └── resources/
│   │       ├── db/
│   │       │   └── migration/
│   │       │       ├── V1__init.sql
│   │       │       ├── V2__create_users.sql
│   │       │       ├── V3__create_contracts.sql
│   │       │       ├── V4__create_chat_messages.sql
│   │       │       ├── V5__create_payments.sql
│   │       │       ├── V6__create_charges.sql
│   │       │       ├── V7__create_password_reset_codes.sql
│   │       │       ├── V8__cascade_ledgers.sql           # ON DELETE CASCADE for payments and charges
│   │       │       └── V9__create_payment_orders.sql     # payment_orders: Privat24 payments in progress
│   │       ├── mail/
│   │       │   └── password-reset.html                   # HTML template of the recovery email
│   │       └── application.properties                    # Every value comes from .env or the environment
│   └── test/
│       ├── java/net/superinternet/backend/
│       │   ├── config/
│       │   │   ├── AdminBootstrapTest.java
│       │   │   ├── OpenApiDocsTest.java
│       │   │   └── SecurityDefaultsTest.java
│       │   ├── repository/
│       │   │   ├── ChatMessageRepositoryTest.java
│       │   │   ├── ContractRepositoryTest.java
│       │   │   └── UserRepositoryTest.java
│       │   ├── security/
│       │   │   ├── GoogleLoginSuccessHandlerTest.java
│       │   │   ├── GoogleOAuthFlowTest.java
│       │   │   └── JwtServiceTest.java
│       │   ├── service/
│       │   │   ├── EmailJsPasswordResetMailerTest.java
│       │   │   ├── GoogleAccountServiceTest.java
│       │   │   └── SmtpPasswordResetMailerTest.java
│       │   ├── web/
│       │   │   ├── AccountDeletionTest.java
│       │   │   ├── BillingFlowTest.java
│       │   │   ├── ChatConversationsTest.java
│       │   │   ├── ChatFlowTest.java
│       │   │   ├── ContractFlowTest.java
│       │   │   ├── ContractManagementTest.java
│       │   │   ├── EquipmentFlowTest.java
│       │   │   ├── HealthControllerTest.java
│       │   │   ├── PasswordRecoveryTest.java
│       │   │   ├── PasswordSetupTest.java
│       │   │   ├── PaymentDeclinedTest.java
│       │   │   ├── PaymentFlowTest.java
│       │   │   ├── Privat24NotConfiguredTest.java
│       │   │   ├── Privat24PaymentTest.java
│       │   │   ├── ProfileContractSyncTest.java
│       │   │   ├── ProfileTest.java
│       │   │   ├── ProfileUpdateTest.java
│       │   │   ├── RecurringPaymentTest.java
│       │   │   ├── RoleAccessTest.java
│       │   │   └── TicketClosingTest.java
│       │   ├── AuthControllerTest.java
│       │   ├── BackendApplicationTests.java
│       │   ├── TestBackendApplication.java               # Runs the app on a Testcontainers database (dev helper)
│       │   └── TestcontainersConfiguration.java          # PostgreSQL 18 container; loads .env for the tests
│       └── resources/
│           └── application.properties                    # Test configuration
├── .gitattributes
├── .gitignore
├── compose.yaml                                          # PostgreSQL 18 for development (port 5433)
├── Dockerfile                                            # Two-stage image: build with JDK 25, run on a JRE as a non-root user
├── LICENSE
├── mvnw
├── mvnw.cmd
├── pack-release.sh                                       # Packs the source and the Docker image as archives for a GitHub Release
├── pom.xml
├── push-image.sh                                         # Builds the image and pushes it to ghcr.io (see Deployment)
├── README.md
└── render.yaml                                           # Render Blueprint: web service, health check, every environment variable
```

## Security

- Passwords: BCrypt, never returned in responses (`hasPassword` only says whether one exists); accounts created through
  Google have no password until the owner sets one
- Session: stateless, Bearer JWT (HS256) only; CSRF is disabled on purpose because there are no cookie sessions.
  Everything is denied by default, only `login`, `register`, password recovery, `health`, the bank callback and the
  documentation are open
- Permissions: `@PreAuthorize` on every method; the user id comes from the token, not from the request (someone else's
  balance, chat or contract cannot be targeted); admin accounts cannot be deleted
- Money: the balance changes under a row lock (`SELECT … FOR UPDATE`), amounts are checked for range and precision, the
  database enforces `CHECK (balance >= 0)`; the `payments` and `charges` ledgers are append-only
- Bank callback: it is the only open endpoint that moves money, so it trusts nothing but the signature of the request
  (compared in constant time), then checks that the amount and the currency equal the stored order; a finished order
  ignores repeats, and the `sandbox` status counts only in test mode. Card data never reaches the server
- Password recovery: the code is stored as a hash, lives 15 minutes, is single-use and locked after 5 attempts; the
  response is identical for existing and unknown addresses, and the hash comparison always runs (so timing does not
  reveal whether an account exists)
- Errors: one `ProblemDetail` format, no stack traces or internals in responses
- Secrets (`JWT_SECRET`, passwords, LiqPay and Google keys) live only in `.env`/`JWT.env` or the server environment;
  the local files are in `.gitignore`
- Docker image: runs as a non-root user

## Known Limitations

- Tokens cannot be revoked: after a password reset an old token stays valid until it expires (1 hour). The token of a
  deleted account is rejected, because the user is loaded again
- The frontend keeps the token in `localStorage`, so it is readable by script on the page (the frontend sanitizes its
  input); there is no refresh token
- Tariff prices are the same for every client and are set in `.env` (there is no tariff table, and the API does not
  expose them); the full month is charged without proration, and missed months do not accumulate
- The recovery email is sent in a background task without a queue or retries: if the mail provider is down, the code
  is lost and the user has to request a new one (after the 60-second cooldown)
- The chat conversation list and the payment histories have no pagination
- There is no refund, partial payment or payment cancellation flow for Privat24 orders; a `PENDING` order that the bank
  never confirms simply stays `PENDING`

## Author

VSCRM ([@VSCRM](https://github.com/VSCRM)): [https://github.com/VSCRM](https://github.com/VSCRM)

## License

[MIT](./LICENSE) — do whatever you want with the code, attribution is appreciated, no warranty.
