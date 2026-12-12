# Library Management System

[![CI](https://github.com/KAREEMALMOSAFII/library-management-system/actions/workflows/ci.yml/badge.svg)](https://github.com/KAREEMALMOSAFII/library-management-system/actions/workflows/ci.yml) [![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A REST API for running a small library: manage books and patrons, lend and return books, and keep a borrowing history. Built with Spring Boot 3 and PostgreSQL, secured with JWT.

I built it as a backend exercise and used it to practise the things a real service needs beyond CRUD: stateless authentication, Redis caching, transactions, request validation, centralised error handling and AOP logging.

## Stack

Java 17, Spring Boot 3.2, Spring Security with JWT, Spring Data JPA, PostgreSQL, Redis, AspectJ, JUnit 5 and Mockito, Docker, Maven.

## Features

- **JWT security.** Patrons register and log in at `/api/Auth/**` and receive a token. Every other endpoint requires `Authorization: Bearer <token>`. Tokens are stored so they can be revoked on logout.
- **Redis caching.** Book and patron services use `@CachePut` and `@CacheEvict`, with a 60-minute TTL and JSON-serialised values.
- **Transactions.** Writes use `@Transactional`, so a failed operation does not leave half-written data.
- **Validation.** Request bodies are validated with Bean Validation, and passwords against Passay rules.
- **Central error handling.** One `@RestControllerAdvice` turns exceptions into consistent JSON errors.
- **AOP logging.** An aspect logs every service call, failures, and execution time in milliseconds.
- **Unit tests.** `BookService` and `PatronService` are tested with JUnit 5 and Mockito.

## API

Interactive documentation (Swagger UI) is served at `/swagger-ui.html` and the OpenAPI document at `/v3/api-docs`, both without a token.

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/Auth/Register/patron` | Register a patron, returns a token |
| `POST` | `/api/Auth/Login` | Log in with email and password, returns a token |
| `GET` `POST` | `/api/books` | List books, add a book |
| `GET` `PUT` `DELETE` | `/api/books/{id}` | Read, update, delete a book |
| `GET` `POST` | `/api/patrons` | List patrons, add a patron |
| `GET` `PUT` `DELETE` | `/api/patrons/{id}` | Read, update, delete a patron |
| `POST` | `/api/borrow/{bookId}/patron/{patronId}` | Lend a book to a patron |
| `PUT` | `/api/return/{bookId}/patron/{patronId}` | Record the return |
| `POST` | `/logout` | Revoke the current token |

A book has an `author`, `publicationYear`, `isbn` and `description`. A patron has a `name`, `email`, `password`, `phone_number` and `address`.

### Try it

```bash
# register, the response contains a token
curl -X POST localhost:8080/api/Auth/Register/patron \
  -H 'Content-Type: application/json' \
  -d '{"name":"Ada","email":"ada@example.com","password":"Str0ng!Passw0rd","phone_number":"0123456789","address":"1 Main St"}'

# use the token
curl localhost:8080/api/books -H "Authorization: Bearer $TOKEN"
```

## Run it

You need JDK 17 and Docker.

```bash
cp .env.example .env              # then fill in the values
docker compose up -d              # PostgreSQL on :5777 and Redis on :6379
set -a; source .env; set +a       # export the same variables for the app
./mvnw spring-boot:run            # http://localhost:8080
```

Run the tests with `./mvnw test`.

### Configuration

Secrets are read from environment variables, so none are stored in the repository. The app will not start until the required ones are set.

| Variable | Purpose |
| --- | --- |
| `DATASOURCE_USERNAME`, `DATASOURCE_PASSWORD` | PostgreSQL user, also used by `docker-compose.yml` |
| `DATABASE_URL` | Optional, defaults to `jdbc:postgresql://localhost:5777/library` |
| `REDIS_PASSWORD`, `REDIS_HOST`, `REDIS_PORT`, `REDIS_SSL` | Redis connection |
| `JWT_SECRET_KEY` | Base64 key of at least 256 bits: `openssl rand -base64 32` |

## Deploying

The `Dockerfile` builds the jar and runs it on port 8080. `.github/workflows/render_deploy.yml` triggers a Render deploy through a deploy hook: add the hook URL as a repository secret named `RENDER_LMS_HOOK`, then run the workflow manually.

## Project layout

```
src/main/java/LibraryManagementSystem/
├── SpringBootApplication.java
├── LibraryPackage/             the library domain
│   ├── Controllers/            Auth, Book, Patron, Borrowing
│   ├── Services/               business logic, caching, transactions
│   ├── Models/                 Book, Patron, BorrowingRecord (JPA entities)
│   ├── Repositories/
│   └── Requests/               request bodies with validation rules
└── ManagingPackage/            cross-cutting infrastructure
    ├── Security/               JWT service, filter, config, token store
    ├── Caching/                Redis cache manager
    ├── Aspect/                 AOP logging
    ├── ExceptionHandler/       global error handling
    └── Validator/, annotation/ request and password validation
src/test/                       unit tests for the book and patron services
```

## Tests

`mvn verify` runs the Mockito unit tests for the book and patron services, then an HTTP integration suite (`LibraryApiIT`: register, login, token required, create and list books). The integration suite needs PostgreSQL, Redis and the variables from `.env.example`; CI starts both databases as service containers, and without `JWT_SECRET_KEY` set those tests are skipped.
