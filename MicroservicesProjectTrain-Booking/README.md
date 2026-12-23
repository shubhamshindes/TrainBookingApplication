# IRCTC Microservices — Local Development Guide

A Spring Boot microservices application for train booking (IRCTC-style), built with Java 25 LTS, Spring Cloud, MySQL, Redis, and Apache Kafka, with integrated monitoring (Prometheus, Grafana, Zipkin, SonarQube).

---

## Architecture

```
                        ┌──────────────────┐
     Client              │   API Gateway    │  :8080
     ───────────────────▶│  (Spring Cloud)  │
                        └────────┬─────────┘
                                 │ routes via Eureka
         ┌───────────────────────┼───────────────────────┬───────────────────────┐
         ▼                       ▼                       ▼                       ▼
 ┌──────────────┐        ┌──────────────┐        ┌──────────────┐        ┌──────────────┐
 │ user-service │        │train-service │        │booking-service│       │payment-service│
 │    :8081     │        │    :8082     │        │    :8083     │        │    :8084     │
 └──────┬───────┘        └──────┬───────┘        └──────┬───────┘        └──────┬───────┘
        │                       │                       │                       │
        ▼                       ▼                       ▼                       ▼
 ┌──────────────┐        ┌──────────────┐        ┌──────────────┐        ┌──────────────┐
 │   user_db    │        │   train_db   │        │  booking_db  │        │  payment_db  │
 └──────┬───────┘        └──────┬───────┘        └──────┬───────┘        └──────┬───────┘
        │                       │                       │                       │
        └───────────────────────┴─────────┬─────────────┴───────────────────────┘
                                          │
                                          ▼ User profile cache
                                ┌──────────────────┐
                                │   Redis :6379    │
                                └──────────────────┘

                                        │ Kafka Events
                                        ▼
                               ┌──────────────────┐
                               │notification-serv.│ :8085
                               └──────────────────┘
```

- **Service Discovery**: Eureka Server (`:8761`)
- **API Gateway**: Spring Cloud Gateway (`:8080`)
- **Event Streaming**: Apache Kafka (`:9092`) & Zookeeper (`:2181`)
- **Metrics & Observability**: Prometheus (`:9090`), Grafana (`:3000`), and Zipkin (`:9411`)
- **Code Quality**: SonarQube (`:9000`)

---

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| Java JDK | 25 LTS | Set `JAVA_HOME` |
| Apache Maven | 3.6+ | Available in `PATH` |
| Docker Desktop | Any recent | Must be **running** before startup |

---

## Quick Start (Recommended)

### Option A — One-command launch

Open PowerShell **as Administrator** in the project root and run:

```powershell
.\start-local.ps1
```

This will:
1. Pull and start infrastructure containers (**MySQL 8**, **Redis 7**, **Kafka/Zookeeper**, **Prometheus/Grafana**, **Zipkin**, **SonarQube**).
2. Wait until MySQL and Redis are healthy.
3. Build the project with Maven (skipping tests).
4. Generate a temporary local JWT signing key if `APP_SECURITY_JWT_SECRET` is not set.
5. Launch each service in its own terminal window with the same JWT signing key.

### Option B — Manual step-by-step

#### 1. Start infrastructure

```powershell
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
$env:APP_SECURITY_JWT_SECRET = [Convert]::ToBase64String($bytes)
docker compose up -d
```

Keep this variable set when starting all application containers. The launcher in
Option A generates a temporary key automatically for local service processes.
For deployments, inject a managed secret through the environment and never use
an ephemeral development key.

Wait ~30 seconds for MySQL and Kafka to initialise.

#### 2. Build the shared library

```powershell
cd common-utils
mvn install -DskipTests
cd ..
```

#### 3. Build all services

```powershell
mvn install -DskipTests
```

#### 4. Start services (each in a separate terminal, in this order)

```powershell
# Terminal 1 — Service Discovery (wait ~20s before starting others)
java -jar eureka-server/target/eureka-server-0.0.1-SNAPSHOT.jar

# Terminal 2 — API Gateway
java -jar api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar

# Terminal 3 — User Service
# Set APP_SECURITY_JWT_SECRET to the same Base64-encoded key in each service terminal.
java -jar user-service/target/user-service-0.0.1-SNAPSHOT.jar

# Terminal 4 — Train Service
java -jar train-service/target/train-service-0.0.1-SNAPSHOT.jar

# Terminal 5 — Booking Service
java -jar booking-service/target/booking-service-0.0.1-SNAPSHOT.jar

# Terminal 6 — Payment Service
java -jar payment-service/target/payment-service-0.0.1-SNAPSHOT.jar

# Terminal 7 — Notification Service
java -jar notification-service/target/notification-service-0.0.1-SNAPSHOT.jar
```

---

## Service Endpoints & Tools

| Service / Tool | Local URL | Purpose |
|---|---|---|
| **Eureka Dashboard** | http://localhost:8761 | Service registry UI |
| **API Gateway** | http://localhost:8080 | All external requests go here |
| **user-service** | http://localhost:8081 | User signup, login, profile management |
| **train-service** | http://localhost:8082 | Train schedules & search |
| **booking-service** | http://localhost:8083 | Handles ticket bookings |
| **RAG vector database** | http://localhost:5432 | Local PostgreSQL/pgvector store for help documents |
| **payment-service** | http://localhost:8084 | Processes transactions and issues events |
| **notification-service**| http://localhost:8085 | Consumes Kafka events to send notifications |
| **SonarQube Dashboard**| http://localhost:9000 | Code quality and code coverage dashboard |
| **Prometheus** | http://localhost:9090 | Metrics collection scraper |
| **Grafana** | http://localhost:3000 | Metrics dashboard |
| **Zipkin** | http://localhost:9411 | Distributed tracing UI |
| **Booking Swagger UI** | http://localhost:8083/swagger-ui/index.html | OpenAPI docs |

### Administrator access

Passenger registration always creates a `USER` account. Administrators sign in
through `http://localhost:4200/admin/login` (or `/admin/login` on the deployed
frontend). The initial administrator is provisioned once at
`/admin/setup` using an `ADMIN_BOOTSTRAP_TOKEN` of at least 32 characters,
supplied by the operator through the environment or `.env`; the token is never
stored in the account.
Set the same value in the user-service environment, restart user-service, and
complete setup. The setup endpoint closes after the first administrator exists.
Afterward, existing administrators can grant or remove admin access in the
admin Users screen. Keep the bootstrap token secret and unset it after setup.

### Sign-in verification and password recovery

Sign-in requires a second verification code after the username and password are
accepted. Users choose email or SMS before signing in. The API returns no JWT
until that code is verified. SMS sign-in is available only after the account's
mobile number has been verified. Codes expire after 10 minutes, allow five
attempts, and can be resent once per minute. New accounts verify their email
address or mobile number during signup. Users choose email or SMS when signing
up and signing in. A mobile number is eligible for sign-in and recovery SMS
only after it has been verified.

The user service supports email codes through SMTP and mobile codes through
Twilio. The `start-local.ps1` setup connects to local Mailpit at
<http://localhost:8025> via `localhost:1025`; those messages are not delivered
to Gmail. For Gmail, configure
`MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`,
`MAIL_USERNAME` as the Gmail address, `MAIL_PASSWORD` as a Google App Password,
`MAIL_FROM` as that Gmail address, and set `MAIL_SMTP_AUTH=true` and
`MAIL_SMTP_STARTTLS=true`. Do not put a normal Gmail account password in the
environment. When running services directly with `start-local.ps1`, the script
loads these `MAIL_*` values from `.env`. For Docker Compose, set
`DOCKER_MAIL_HOST=smtp.gmail.com` to use Gmail; the default is the local Mailpit
inbox at <http://localhost:8025> when `DOCKER_MAIL_HOST=mailpit`; if unset,
Docker Compose uses `MAIL_HOST`.

Password recovery asks for the account email and lets the user choose email or
SMS. SMS recovery is available only when the account has a verified mobile
number. To enable SMS, set `SMS_PROVIDER=twilio`,
`TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM_NUMBER` in `.env` or
the deployment environment. Keep these credentials out of source control.
Mobile numbers use international format, such as `+919876543210`. Users can add
or edit the number in **Account**; a changed number must be verified again.

Recovery codes expire after 10 minutes, can be requested once per minute per
account, and allow at most five verification attempts. The request message does
not confirm whether an email matches an account; the API returns 503 if delivery
cannot complete. Restart the user service after changing provider settings.
The frontend flow is available from **Forgot password?** and handles
the selected delivery method. Passwords must be 12 to 72 characters.

### API Routes (via Gateway :8080)

| Path | Routed to |
|---|---|
| `POST /public/register` | user-service |
| `POST /public/login` | validate password and send sign-in verification code |
| `POST /public/login/verify` | verify sign-in code and return JWT |
| `GET /public/admin-bootstrap/status` | user-service |
| `POST /public/admin-bootstrap` | one-time initial administrator setup |
| `POST /public/email-verification/request` | send a signup email verification OTP |
| `POST /public/email-verification/verify` | verify the signup email OTP |
| `POST /public/phone-verification/request` | send a signup/account mobile verification OTP |
| `POST /public/phone-verification/verify` | verify an account mobile number for SMS recovery |
| `POST /public/password-reset/request` | send a password reset OTP by the selected email or SMS method |
| `POST /public/password-reset/complete` | verify OTP and update password |
| `GET  /user/**` | user-service |
| `GET  /trains/**` | train-service |
| `GET  /bookings/**` | booking-service |
| `POST /bookings/assistant/ask` | booking-service (authenticated help assistant) |

---

## Database Configuration

The application uses **MySQL 8** with decoupled databases for each microservice to enforce the Database-per-Service pattern.

- **Host**: `localhost:3306`
- **Username**: `root`
- **Credentials**: The checked-in credentials are for local development only. Supply datasource credentials through the deployment environment or a secret manager.
- **Databases**:
  - `user_db` (for user-service)
  - `train_db` (for train-service)
  - `booking_db` (for booking-service)
  - `payment_db` (for payment-service)
- **Schema management**: Hibernate `ddl-auto=update` (tables created automatically on first run via `init.sql`)

## RAG Help Assistant (Optional)

The booking service includes an authenticated help endpoint that retrieves
answers from Markdown files in `booking-service/src/main/resources/rag/`. The
local infrastructure compose file starts a separate pgvector database for
those document embeddings. The assistant is disabled unless `RAG_ENABLED=true`.
It combines keyword and semantic search to find relevant help excerpts before
asking Gemini to write a concise, grounded answer. The response budget is 768
tokens; unavailable policies and information are not guessed.

Before enabling it, replace the placeholder text in `booking-policies.md` and
`faq.md` with approved help content. The assistant does not index live trains
or send booking details to the language model. It uses Gemini 3.8 Flash for
chat and Voyage AI for embeddings. For local use, copy `.env.example` to `.env`,
fill in the Gemini and Voyage API keys, and set `RAG_ENABLED=true`. The local launcher reads
`.env` and passes those settings to the Java service processes:

```powershell
Copy-Item .env.example .env
# Edit .env and add the provider keys; then:
.\start-local.ps1
```

The API is `POST http://localhost:8080/bookings/assistant/ask` with a JSON body
such as `{"question":"How do I book a train?"}` and a valid user JWT. Responses
include the answer and source filenames. The request limit is 2,000 characters.
`.env` is excluded from Git. The sample database passwords are for local
development; use managed secrets for deployed environments.

---

## Stopping Everything

```powershell
# Stop infra containers (including DBs, Redis, Kafka, and Monitoring tools)
.\start-local.ps1 -StopInfra

# Or manually
docker compose down
```

---

## Module Overview

| Module | Description |
|---|---|
| `common-utils` | Shared library: JWT security, JWT configuration, and stable API error responses |
| `eureka-server` | Netflix Eureka service discovery server |
| `api-gateway` | Spring Cloud Gateway — routes and load-balances via Eureka |
| `user-service` | Registration, login, JWT issuance, user profile |
| `train-service` | Train CRUD and availability data |
| `booking-service` | Booking creation/cancellation; calls train-service via Feign |
| `payment-service` | Payment processing, integrated with Kafka to produce payment events |
| `notification-service`| Listens to Kafka topics to send notifications to users |

Redis caching is configured only in `user-service`, the only service currently
using Spring Cache. The shared library does not make every service depend on
Redis. Set the same `APP_SECURITY_JWT_SECRET` on all backend service instances;
it must be Base64 and decode to at least 32 random bytes. Token lifetime can be
overridden with `APP_SECURITY_JWT_EXPIRATION` (default `24h`).

## Angular Frontend

The Trackline train booking UI is in [frontend](frontend/README.md). Start the API services first, then run npm install and npm start from that directory. The Angular development server proxies API calls to the gateway on http://localhost:8080.
