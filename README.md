# Secure Banking API

A simplified digital banking backend built with **Java 17 and Spring Boot**.

Real core-banking systems are huge. This project takes their central ideas and solves a small version of them well:
customers register, open accounts, deposit, withdraw and transfer money, and every action is recorded in an audit trail.
The focus is on doing money movement **correctly**: no lost updates, no half-finished transfers, no access to other people's accounts.

## Concepts demonstrated

| Concept | Where to look |
|---|---|
| REST API design with proper HTTP status codes | `controller/` |
| Layered architecture (controller, service, repository, entity, DTO) | whole `src/main/java` tree |
| Spring Data JPA / Hibernate entities and custom JPQL queries | `entity/`, `repository/` |
| Stateless authentication with **JWT** and **Spring Security** | `security/`, `config/SecurityConfig.java` |
| Role-based access control (CUSTOMER vs ADMIN) | `SecurityConfig`, `AdminController` |
| Password hashing with BCrypt | `SecurityConfig`, `AuthService` |
| **@Transactional**: a transfer is all-or-nothing | `service/TransferService.java` |
| **Pessimistic locking** (`SELECT ... FOR UPDATE`) against lost updates | `AccountRepository.findByAccountNumberForUpdate` |
| Deadlock avoidance by locking rows in a fixed order | `TransferService.transfer` |
| Transaction propagation: `REQUIRES_NEW` keeps failed attempts in the audit log after a rollback | `service/AuditService.java` |
| Money as `BigDecimal`, never `double` | `entity/Account.java` |
| Bean Validation (`@Valid`, `@NotBlank`, `@DecimalMin`) | `dto/` |
| Centralised error handling with `@RestControllerAdvice` | `exception/GlobalExceptionHandler.java` |
| Pagination | statement endpoint |
| Unit tests (JUnit 5 + Mockito), integration tests (MockMvc), a **multithreaded concurrency test** | `src/test/java` |
| API documentation with Swagger / OpenAPI | `/swagger-ui.html` |

## Business rules

- A customer can only see and use their own accounts (otherwise `403`)
- Balance can never go below zero (`422 Unprocessable Entity`)
- No transfers to the same account
- Daily transfer limit per account (default 50,000, set in `application.properties`)
- Every action, successful or not, is written to the audit log; only admins can read it

## Tech stack

Java 17 · Spring Boot 3.3 · Spring Web · Spring Security · JWT (jjwt) · Spring Data JPA (Hibernate) · H2 / MySQL · Maven · JUnit 5 · Mockito · Swagger (springdoc)

## Run it

Requirements: Java 17+ and Maven.

```bash
mvn spring-boot:run
```

The app starts on http://localhost:8080 with an in-memory H2 database, so no setup is needed.

- Swagger UI: http://localhost:8080/swagger-ui.html
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:bankdb`, user `sa`, empty password)
- Admin login created on startup: `admin@bank.com` / `admin123`

### With MySQL

```bash
docker compose up -d                              # starts MySQL 8 on port 3306
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

## Run the tests

```bash
mvn test
```

The tests are also run automatically by GitHub Actions on every push (`.github/workflows/ci.yml`).

| Test class | What it checks |
|---|---|
| `AccountServiceTest` | deposit, withdraw, insufficient funds, ownership (Mockito unit tests) |
| `TransferServiceTest` | successful transfer, same-account, daily limit, insufficient balance |
| `JwtServiceTest` | valid token, wrong user, expired token, forged signature |
| `BankingApiIntegrationTest` | full HTTP flow, rollback on failure, 401/403/422/400 responses, audit of failed attempts |
| `ConcurrentWithdrawalTest` | 20 threads withdraw at once from 1,000: exactly 10 succeed, balance ends at exactly 0 |

## API overview

| Method | Endpoint | Who | Description |
|---|---|---|---|
| POST | `/api/auth/register` | anyone | Register a customer, returns a JWT |
| POST | `/api/auth/login` | anyone | Log in, returns a JWT |
| POST | `/api/accounts` | customer | Open a new account |
| GET | `/api/accounts` | customer | List my accounts |
| GET | `/api/accounts/{number}` | owner | Account details and balance |
| POST | `/api/accounts/{number}/deposit` | owner | Deposit `{ "amount": 500 }` |
| POST | `/api/accounts/{number}/withdraw` | owner | Withdraw `{ "amount": 200 }` |
| GET | `/api/accounts/{number}/transactions?page=0&size=10` | owner | Paged statement, newest first |
| POST | `/api/transfers` | owner of source | `{ "fromAccount", "toAccount", "amount", "description" }` |
| GET | `/api/admin/accounts` | admin | All accounts |
| GET | `/api/admin/audit-logs?actor=email` | admin | Audit trail |

### Quick try with curl

```bash
# register and keep the token
TOKEN=$(curl -s -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"fullName":"Ravi","email":"ravi@example.com","password":"secret123"}' | jq -r .token)

# open an account and deposit
ACC=$(curl -s -X POST localhost:8080/api/accounts -H "Authorization: Bearer $TOKEN" | jq -r .accountNumber)
curl -s -X POST localhost:8080/api/accounts/$ACC/deposit -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"amount":5000}'
```

## How a transfer stays safe

1. Both account rows are locked with `SELECT ... FOR UPDATE`, always in the same order, so concurrent transfers wait for each other instead of overwriting each other or deadlocking.
2. Ownership, the daily limit and the balance are checked.
3. Debit, credit and the transaction record happen inside one `@Transactional` method. If any step throws, the database rolls all of it back.
4. A failure is written to the audit log in a separate `REQUIRES_NEW` transaction, so the record survives the rollback.

## Project structure

```
src/main/java/com/hemanth/banking
├── config/        security, Swagger, startup data
├── controller/    REST endpoints
├── dto/           request and response records
├── entity/        JPA entities
├── exception/     custom exceptions and global handler
├── repository/    Spring Data repositories
├── security/      JWT service and filter
└── service/       business logic
```
