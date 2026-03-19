# Mini Core Banking System

A production-ready **microservices-based Core Banking System** built with **Java 17 + Spring Boot 3.2** and **PostgreSQL**. Demonstrates industry-standard patterns including JWT authentication, rate limiting, atomic transactions, and Docker-based deployment.

---

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Microservices](#microservices)
- [Database Structure](#database-structure)
- [How Services Communicate](#how-services-communicate)
- [Security Model](#security-model)
- [Prerequisites](#prerequisites)
- [Running Locally (Without Docker)](#running-locally-without-docker)
- [Running with Docker Compose](#running-with-docker-compose)
- [API Reference & Example Requests](#api-reference--example-requests)
- [Project Structure](#project-structure)
- [Design Decisions](#design-decisions)

---

## Architecture Overview

```
                        ┌─────────────────────────────┐
                        │         Clients              │
                        │  (Browser / Postman / App)  │
                        └──────────────┬──────────────┘
                                       │ HTTP :8080
                        ┌──────────────▼──────────────┐
                        │         API Gateway          │
                        │        (port 8080)           │
                        │  ┌────────────────────────┐  │
                        │  │  JWT Auth Filter       │  │
                        │  │  Rate Limiting (5/sec) │  │
                        │  │  Request Logging       │  │
                        │  └────────────────────────┘  │
                        └──────┬──────────────┬────────┘
                               │              │
              /api/users/**    │              │  /api/accounts/**
              /api/auth/**     │              │
                  ┌────────────▼───┐    ┌─────▼──────────┐
                  │  User Service  │    │ Account Service │
                  │  (port 8081)   │    │  (port 8082)    │
                  │                │    │                 │
                  │ - Registration │    │ - Balances      │
                  │ - Login/JWT    │    │ - Deposits      │
                  │ - User CRUD    │    │ - Withdrawals   │
                  └───────┬────────┘    │ - Transfers     │
                          │             │ - Transactions  │
                  ┌───────▼────────┐    └──────┬──────────┘
                  │ PostgreSQL     │           │
                  │ banking_users  │    ┌──────▼──────────┐
                  │                │    │ PostgreSQL       │
                  │ users table    │    │ banking_accounts │
                  └────────────────┘    │                  │
                                        │ accounts table   │
                                        │ transactions tbl │
                                        └──────────────────┘
```

### Key Design Principles

| Principle | Implementation |
|-----------|----------------|
| **Single Entry Point** | All clients talk to API Gateway only (port 8080) |
| **Database per Service** | User Service owns `banking_users`, Account Service owns `banking_accounts` |
| **Stateless Auth** | JWT tokens — no server-side sessions |
| **Atomic Transactions** | Spring `@Transactional` ensures transfer consistency |
| **Financial Precision** | `BigDecimal` for all money values (no float/double) |

---

## Microservices

### 1. API Gateway (port 8080)

The single public-facing entry point. Built with **Spring Cloud Gateway** (WebFlux/reactive).

**Responsibilities:**
- **Routing**: `StripPrefix` filter removes `/api` before forwarding
  - `/api/auth/**` → User Service (`:8081/auth/**`)
  - `/api/users/**` → User Service (`:8081/users/**`)
  - `/api/accounts/**` → Account Service (`:8082/accounts/**`)
- **JWT Authentication**: Validates Bearer tokens; forwards `X-Auth-User-Email` and `X-Auth-User-Role` headers to downstream services
- **Rate Limiting**: Token bucket algorithm (Bucket4j) — 5 requests/sec per user/IP
- **Request Logging**: Logs method, path, status code, and duration for every request

**Filter Execution Order:**
```
Request → JwtAuthenticationFilter (order: -1)
        → RateLimitingFilter      (order:  0)
        → RequestLoggingFilter    (order:  1)
        → [Upstream Service]
```

### 2. User Service (port 8081)

Handles user registration, authentication, and profile management.

**Endpoints:**

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `POST` | `/users` | Public | Register new user |
| `GET` | `/users/{id}` | JWT | Get user profile |
| `PUT` | `/users/{id}` | JWT | Update user profile |
| `DELETE` | `/users/{id}` | Admin | Delete user |
| `POST` | `/auth/login` | Public | Login, returns JWT |

**Features:**
- BCrypt password hashing (never stored in plaintext)
- Unique account number generation (`ACC` + 10 digits)
- Role-based access: `CUSTOMER` (default) and `ADMIN`

### 3. Account Service (port 8082)

Handles all financial operations with complete audit trail.

**Endpoints:**

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `POST` | `/accounts/create` | Public | Create account for user |
| `GET` | `/accounts/{userId}` | JWT | Get balance |
| `POST` | `/accounts/{userId}/deposit` | JWT | Deposit money |
| `POST` | `/accounts/{userId}/withdraw` | JWT | Withdraw money |
| `POST` | `/accounts/transfer` | JWT | Transfer between users |
| `GET` | `/accounts/{userId}/transactions` | JWT | Transaction history |

**Features:**
- Atomic transfers using `@Transactional`
- Insufficient funds validation (returns 422)
- Dual transaction records for transfers (TRANSFER_OUT + TRANSFER_IN)
- BigDecimal precision for all monetary amounts

---

## Database Structure

### User Service Database: `banking_users`

```sql
CREATE TABLE users (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    email          VARCHAR(150) NOT NULL UNIQUE,   -- Login username
    password       VARCHAR(255) NOT NULL,           -- BCrypt hash
    account_number VARCHAR(20)  NOT NULL UNIQUE,   -- e.g., ACC1234567890
    role           VARCHAR(20)  NOT NULL DEFAULT 'CUSTOMER',
    created_at     TIMESTAMP NOT NULL DEFAULT NOW()
);
```

### Account Service Database: `banking_accounts`

```sql
CREATE TABLE accounts (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL UNIQUE,              -- Ref to User Service user.id
    balance    DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE transactions (
    id          BIGSERIAL PRIMARY KEY,
    account_id  BIGINT NOT NULL REFERENCES accounts(id),
    type        VARCHAR(20) NOT NULL,   -- DEPOSIT | WITHDRAWAL | TRANSFER_IN | TRANSFER_OUT
    amount      DECIMAL(15, 2) NOT NULL,
    description VARCHAR(255),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
```

**Entity Relationship:**
```
users (User Service DB)          accounts (Account Service DB)
┌─────────────────────┐          ┌──────────────────────────┐
│ id          BIGINT  │◄────────►│ user_id    BIGINT UNIQUE │
│ name                │  (by ID) │ balance    DECIMAL       │
│ email       UNIQUE  │          │ id         BIGINT PK     │
│ password            │          └──────────┬───────────────┘
│ account_number      │                     │
│ role                │          ┌──────────▼───────────────┐
└─────────────────────┘          │ transactions             │
                                  │ account_id FK            │
                                  │ type, amount, created_at │
                                  └──────────────────────────┘
```

> **Note:** There is no cross-service foreign key. Each service owns its data. The `user_id` in the accounts table is a logical reference, not a database FK constraint. This is the **Database per Service** microservices pattern.

---

## How Services Communicate

### Client → Gateway → Service (standard flow)

```
Client: POST /api/accounts/transfer
  → API Gateway validates JWT
  → Strips /api prefix
  → Forwards to: http://account-service:8082/accounts/transfer
  → Account Service processes the atomic transfer
  → Response flows back through gateway to client
```

**Headers forwarded by Gateway to downstream services:**
- `X-Auth-User-Email`: The authenticated user's email
- `X-Auth-User-Role`: The user's role (CUSTOMER or ADMIN)
- `Authorization`: The original Bearer token (for service-level JWT validation)

### Cross-Service Data Sync (service-to-service)

Since each service has its own database, they must coordinate to stay in sync. Two patterns are used:

#### Pattern 1 — Auto-provisioning (User Service → Account Service)

When a user registers, User Service automatically creates a bank account:

```
Client: POST /api/users { name, email, password }
  │
  ▼
User Service:
  1. Validate email uniqueness
  2. Hash password (BCrypt)
  3. INSERT into banking_users.users
  4. ──► POST http://account-service:8082/accounts/create?userId={newId}
  │         Account Service: INSERT into banking_accounts.accounts
  │         (user_id=newId, balance=0.00)
  ▼
Return UserResponse to client
(account is ready, no second API call needed)
```

**Failure handling:** If Account Service is down at registration time, the user record is still created (the HTTP call is outside the `@Transactional` boundary). The account can be manually created later via `POST /api/accounts/create?userId={id}`.

#### Pattern 2 — Validation-on-demand (Account Service → User Service)

Before creating an account manually, Account Service verifies the user exists:

```
POST /api/accounts/create?userId=999
  │
  ▼
Account Service:
  1. Check no duplicate account
  2. ──► GET http://user-service:8081/users/999
  │         User Service: SELECT * FROM users WHERE id=999
  │         → 404 Not Found? throw ResourceNotFoundException
  │         → 200 OK? proceed
  3. INSERT into banking_accounts.accounts
```

#### Why not a shared database?

| Approach | Pros | Cons |
|----------|------|------|
| Shared DB | Simple, strong consistency | Breaks service isolation, creates tight coupling |
| Sync REST (this project) | Simple, no extra infra | Services are temporarily dependent |
| Async events (Kafka) | Fully decoupled, resilient | Eventual consistency, more infrastructure |

In production, async messaging (Kafka/RabbitMQ) with the **Outbox Pattern** gives the best balance of reliability and decoupling.

---

## Security Model

### JWT Token Flow

```
1. Client: POST /api/auth/login { email, password }
2. User Service: validates credentials, issues signed JWT
3. JWT payload:
   {
     "sub": "user@example.com",   // Subject (email)
     "role": "CUSTOMER",          // Custom claim for RBAC
     "iat": 1234567890,           // Issued at
     "exp": 1234654290            // Expires (24 hours later)
   }
4. Client: includes JWT in all subsequent requests:
   Authorization: Bearer eyJhbGci...

5. API Gateway: validates JWT signature using shared secret
6. Downstream services: can also validate JWT independently
```

### Password Security

- Passwords are hashed with **BCrypt** (default cost factor: 10 = 2^10 iterations)
- BCrypt generates a unique random salt per password
- Original password is never stored or logged

### Rate Limiting

Uses the **Token Bucket algorithm** (Bucket4j):
- Each user/IP gets a bucket with capacity 5
- Each request consumes 1 token
- Bucket refills at 5 tokens/second
- Exceeded limit → `429 Too Many Requests` with `Retry-After: 1` header

---

## Prerequisites

- **Java 17+** (`java -version`)
- **Maven 3.8+** (`mvn -version`)
- **PostgreSQL 14+** (or Docker)
- **Docker & Docker Compose** (optional, for containerized setup)

---

## Running Locally (Without Docker)

### Step 1: Set up PostgreSQL databases

```bash
# Connect to PostgreSQL
psql -U postgres

# Create databases and user
CREATE USER banking_user WITH PASSWORD 'banking_pass';
CREATE DATABASE banking_users OWNER banking_user;
CREATE DATABASE banking_accounts OWNER banking_user;
GRANT ALL PRIVILEGES ON DATABASE banking_users TO banking_user;
GRANT ALL PRIVILEGES ON DATABASE banking_accounts TO banking_user;
\q
```

### Step 2: Start User Service

```bash
cd user-service
mvn spring-boot:run
# Runs on http://localhost:8081
```

### Step 3: Start Account Service

```bash
cd account-service
mvn spring-boot:run
# Runs on http://localhost:8082
```

### Step 4: Start API Gateway

```bash
cd api-gateway
mvn spring-boot:run
# Runs on http://localhost:8080
```

### Environment Variables (optional overrides)

```bash
export DB_USERNAME=banking_user
export DB_PASSWORD=banking_pass
export JWT_SECRET=your-256-bit-base64-secret
```

---

## Running with Docker Compose

```bash
# Build and start all services + PostgreSQL
docker compose up --build

# Start in background
docker compose up -d --build

# View logs
docker compose logs -f api-gateway
docker compose logs -f user-service
docker compose logs -f account-service

# Stop everything (keeps DB data)
docker compose down

# Stop and wipe database volumes
docker compose down -v
```

Services will be available at:
- API Gateway: `http://localhost:8080` (use this for all requests)
- User Service: `http://localhost:8081` (direct, for debugging)
- Account Service: `http://localhost:8082` (direct, for debugging)

---

## API Reference & Example Requests

All requests should go through the API Gateway at `http://localhost:8080`.

### 1. Register a New User

```bash
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Alice Smith",
    "email": "alice@example.com",
    "password": "securepass123"
  }'
```

**Response (201 Created):**
```json
{
  "id": 1,
  "name": "Alice Smith",
  "email": "alice@example.com",
  "accountNumber": "ACC1234567890",
  "role": "CUSTOMER",
  "createdAt": "2024-01-15T10:30:00"
}
```

### 2. Login and Get JWT Token

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "alice@example.com",
    "password": "securepass123"
  }'
```

**Response (200 OK):**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiQ1VTVE9NRVIiLCJzdWIiOiJhbGljZUBleGFtcGxlLmNvbSIsImlhdCI6MTcwNTMxMTQwMCwiZXhwIjoxNzA1Mzk3ODAwfQ.xxx",
  "tokenType": "Bearer",
  "expiresIn": 86400000,
  "role": "CUSTOMER"
}
```

> Save the `token` value — you'll need it for all protected endpoints.

### 3. Create a Bank Account for the User

```bash
curl -X POST "http://localhost:8080/api/accounts/create?userId=1" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

**Response (201 Created):**
```json
{
  "id": 1,
  "userId": 1,
  "balance": 0.00,
  "createdAt": "2024-01-15T10:31:00"
}
```

### 4. Get Account Balance

```bash
curl -X GET http://localhost:8080/api/accounts/1 \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

**Response (200 OK):**
```json
{
  "id": 1,
  "userId": 1,
  "balance": 0.00,
  "createdAt": "2024-01-15T10:31:00"
}
```

### 5. Deposit Money

```bash
curl -X POST http://localhost:8080/api/accounts/1/deposit \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 1000.00,
    "description": "Initial deposit"
  }'
```

**Response (200 OK):**
```json
{
  "id": 1,
  "accountId": 1,
  "type": "DEPOSIT",
  "amount": 1000.00,
  "description": "Initial deposit",
  "createdAt": "2024-01-15T10:32:00"
}
```

### 6. Withdraw Money

```bash
curl -X POST http://localhost:8080/api/accounts/1/withdraw \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 250.00,
    "description": "ATM withdrawal"
  }'
```

**Response (200 OK):** Transaction record with type `WITHDRAWAL`

**Response (422 Unprocessable Entity) - Insufficient funds:**
```json
{
  "status": 422,
  "error": "Insufficient funds",
  "message": "Insufficient funds. Available: 100.00, Requested: 250.00"
}
```

### 7. Transfer Money Between Users

First, register Bob (userId=2) and create his account, then:

```bash
curl -X POST http://localhost:8080/api/accounts/transfer \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "fromUserId": 1,
    "toUserId": 2,
    "amount": 150.00,
    "description": "Rent payment"
  }'
```

**Response (200 OK):** Array of 2 transaction records:
```json
[
  {
    "id": 3,
    "accountId": 1,
    "type": "TRANSFER_OUT",
    "amount": 150.00,
    "description": "Rent payment → userId:2",
    "createdAt": "2024-01-15T10:35:00"
  },
  {
    "id": 4,
    "accountId": 2,
    "type": "TRANSFER_IN",
    "amount": 150.00,
    "description": "Rent payment ← userId:1",
    "createdAt": "2024-01-15T10:35:00"
  }
]
```

### 8. View Transaction History

```bash
curl -X GET http://localhost:8080/api/accounts/1/transactions \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

### 9. Update User Profile

```bash
curl -X PUT http://localhost:8080/api/users/1 \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Alice Johnson"
  }'
```

---

## HTTP Error Codes Reference

| Code | Meaning | Example |
|------|---------|---------|
| `200` | Success | Balance retrieved |
| `201` | Created | User/account created |
| `204` | No Content | User deleted |
| `400` | Bad Request | Validation error (missing field) |
| `401` | Unauthorized | Missing/invalid JWT |
| `403` | Forbidden | Insufficient role (e.g., non-admin deleting user) |
| `404` | Not Found | User/account ID doesn't exist |
| `409` | Conflict | Duplicate email registration |
| `422` | Unprocessable Entity | Insufficient funds |
| `429` | Too Many Requests | Rate limit exceeded |
| `500` | Internal Server Error | Unexpected error |

---

## Project Structure

```
mini-core-banking-system/
├── pom.xml                          # Parent POM (shared dependency management)
│
├── api-gateway/                     # Spring Cloud Gateway (port 8080)
│   ├── src/main/java/com/banking/gateway/
│   │   ├── ApiGatewayApplication.java
│   │   ├── config/
│   │   │   ├── JwtService.java      # JWT validation utility
│   │   │   └── SecurityConfig.java  # WebFlux security config
│   │   ├── filter/
│   │   │   ├── JwtAuthenticationFilter.java  # Auth enforcement
│   │   │   ├── RateLimitingFilter.java        # Token bucket (5 req/s)
│   │   │   └── RequestLoggingFilter.java      # Access logging
│   │   └── model/
│   │       └── JwtClaims.java
│   └── src/main/resources/
│       └── application.yml          # Routes + rate limit config
│
├── user-service/                    # User management (port 8081)
│   ├── src/main/java/com/banking/userservice/
│   │   ├── UserServiceApplication.java
│   │   ├── config/SecurityConfig.java
│   │   ├── controller/
│   │   │   ├── AuthController.java  # POST /auth/login
│   │   │   └── UserController.java  # CRUD /users
│   │   ├── dto/                     # Request/Response DTOs
│   │   ├── entity/User.java         # JPA entity
│   │   ├── exception/               # Custom exceptions + global handler
│   │   ├── repository/UserRepository.java
│   │   ├── security/
│   │   │   ├── JwtService.java      # JWT creation + validation
│   │   │   └── JwtAuthenticationFilter.java
│   │   └── service/
│   │       ├── UserService.java     # Business logic
│   │       └── UserDetailsServiceImpl.java
│   └── src/main/resources/
│       ├── application.yml
│       └── schema.sql               # Database schema
│
├── account-service/                 # Financial operations (port 8082)
│   ├── src/main/java/com/banking/accountservice/
│   │   ├── AccountServiceApplication.java
│   │   ├── config/SecurityConfig.java
│   │   ├── controller/AccountController.java
│   │   ├── dto/                     # Request/Response DTOs
│   │   ├── entity/
│   │   │   ├── Account.java         # Account JPA entity
│   │   │   └── Transaction.java     # Transaction JPA entity
│   │   ├── exception/
│   │   ├── repository/
│   │   │   ├── AccountRepository.java
│   │   │   └── TransactionRepository.java
│   │   ├── security/                # JWT validation (read-only)
│   │   └── service/AccountService.java  # Deposit/withdraw/transfer logic
│   └── src/main/resources/
│       ├── application.yml
│       └── schema.sql
│
├── scripts/
│   └── create-multiple-dbs.sh       # PostgreSQL Docker init script
│
├── docker-compose.yml               # Full stack Docker setup
├── .github/workflows/ci.yml         # GitHub Actions CI/CD
└── README.md
```

---

## Design Decisions

### Why separate databases?
Each service has its own database (`banking_users`, `banking_accounts`). This is the **Database per Service** pattern — it ensures:
- Services are truly independent (different schemas, migration cycles)
- A DB outage in one service doesn't affect others
- Each service can use the optimal database technology

### Why BigDecimal for money?
`double` and `float` are binary floating-point types that cannot represent 0.10 exactly. This leads to rounding errors in financial calculations. `BigDecimal` uses decimal arithmetic and is the industry standard for financial software.

### Why is the transfer atomic?
The `transfer()` method is annotated with `@Transactional`. If anything fails between debiting the sender and crediting the receiver (e.g., a database error), Spring rolls back the entire transaction. Money is neither lost nor created.

### Why token bucket for rate limiting?
The token bucket algorithm allows short bursts (a user can briefly exceed the limit if they have accumulated tokens) while preventing sustained overuse. This is more user-friendly than a fixed window counter, which can be harsh at window boundaries.

### Why forward user headers from Gateway?
Rather than having each downstream service decode the JWT (duplicating logic), the gateway validates the token and passes user identity via `X-Auth-User-Email` and `X-Auth-User-Role` headers. Services can trust these headers because they can only come from the gateway, not from external clients.
