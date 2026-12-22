![CI](https://github.com/divishakushwaha/TaskFlow_Backend/actions/workflows/ci.yml/badge.svg)

## TaskFlow Backend

**Live Demo:** [https://taskflow-backend-0d1e.onrender.com](https://taskflow-backend-0d1e.onrender.com)

**TaskFlow is a multi-user task management backend built with Java 21 and Spring Boot, featuring stateless authentication, ownership-based authorization, persistent PostgreSQL storage, and AI-powered semantic task retrieval.**

The system combines conventional backend engineering with vector-based search, allowing users to retrieve tasks through natural-language queries rather than relying exclusively on exact keyword matches.

**Deployment:** Render (application) · Neon (PostgreSQL + pgvector) · Google Gemini API (embeddings)

---

## 1. Architecture

TaskFlow follows a layered backend architecture that separates HTTP handling, business logic, persistence, authentication, and external AI integration.

### Layer responsibilities

| Layer | Responsibility |
|---|---|
| Security | JWT verification, authentication and request authorization |
| Controller | HTTP endpoints, request parsing and input validation |
| Service | Business rules, ownership enforcement and application logic |
| Repository | Database access through Spring Data JPA |
| Database | Persistent users, tasks and vector embeddings |
| Embedding service | Gemini API integration and embedding generation |
| Global exception handler | Consistent error translation and response formatting |

This separation keeps controllers independent of persistence details and allows business logic to be tested without coupling it to HTTP handling.

---

## 2. Authentication and Authorization

TaskFlow uses stateless authentication through JSON Web Tokens (JWT).

### Authentication lifecycle

1. A user registers using an email and password.
2. The password is hashed using BCrypt before persistence.
3. During login, the submitted credentials are verified against the stored hash.
4. A signed JWT containing the authenticated user's identity is issued.
5. Subsequent requests include the token in the `Authorization: Bearer` header.
6. The JWT authentication filter validates the token and establishes the authenticated principal in Spring Security's SecurityContext.

Tokens expire after one hour.

### Ownership-based authorization

Authentication and authorization are enforced separately.

A valid JWT establishes the user's identity, but does not automatically grant access to every task.

Each task is associated with its owner through a foreign-key relationship:

```text
User
----
id (PK)
email
password_hash

Task
----
id (PK)
title
description
completed
user_id (FK)
embedding
```

Task access is scoped to the authenticated user's identity.

Consequently:

- Users can retrieve and modify only their own tasks.
- Another user's task cannot be read, updated or deleted.
- Cross-user resource requests return `404 Not Found`, avoiding unnecessary disclosure of resource existence.

Ownership enforcement is performed server-side. User identity is derived from the authenticated security context rather than trusted from client-supplied request data.

---

## 3. Persistence and Database Design

PostgreSQL is the primary persistence layer.

Spring Data JPA provides repository abstractions, while Hibernate handles object-relational mapping between Java entities and relational tables.

The `User` and `Task` entities have a one-to-many relationship:

- One user can own multiple tasks.
- Each task belongs to exactly one user.
- The task table maintains the foreign key referencing its owner.

The application uses transactions to maintain consistency across database operations.

Neon provides the hosted PostgreSQL instance used by the deployed application.

### Persistence design

- Relational data is persisted in PostgreSQL.
- Referential integrity is enforced through database relationships.
- Repository operations are abstracted through Spring Data JPA.
- Database credentials are supplied through environment variables.
- PostgreSQL-backed vector storage is provided by the pgvector extension.

---

## 4. Semantic Task Search

TaskFlow extends traditional CRUD functionality with embedding-based semantic retrieval.

Conventional keyword search depends on lexical overlap between a query and stored text. Semantic search instead compares numerical representations of text to retrieve conceptually related tasks.

### Technology

- **Embedding model:** Google Gemini `gemini-embedding-001`
- **Vector storage:** PostgreSQL with pgvector
- **Embedding dimensionality:** 768
- **Similarity metric:** Cosine similarity

### Embedding generation

When task content is created or updated, the backend generates an embedding from the task's title and description.

The embedding represents the semantic information contained in the task as a numerical vector.

The resulting vector is stored alongside the original task record in PostgreSQL.

Embeddings are derived representations of task content; the original title and description remain the source of truth.

### Search lifecycle

For a natural-language search request:

1. The client submits a query to the semantic search endpoint.
2. Spring Security authenticates the user.
3. The backend extracts the user's identity from the security context.
4. Gemini converts the search query into an embedding.
5. PostgreSQL compares the query vector against stored task vectors using pgvector.
6. Results are ordered by semantic similarity.
7. The database query filters by authenticated user ownership.
8. The highest-ranked matching tasks are returned with their similarity scores.

**Example:**

A user searches for:

`exam preparation`

The database may retrieve tasks such as:

- Revise graphs and trees
- Practise recursion problems
- Prepare database exam notes

These tasks can be retrieved even when their titles do not contain the exact search phrase.

### Why semantic search?

The feature demonstrates the use of vector embeddings and similarity-based retrieval within a conventional backend application.

It also introduces several engineering considerations beyond calling an AI API:

- Consistent embedding generation for stored documents and search queries.
- Synchronization of derived embeddings when task content changes.
- Filtering search results by authenticated ownership.
- Handling missing embeddings and external API failures.
- Managing embedding API usage and retry behaviour.

The search endpoint is:

`GET /api/tasks/search?q={query}`

---

## 5. API Design

All task endpoints require a valid JWT.

| Method | Endpoint | Responsibility | Success |
|---|---|---|---|
| POST | `/api/auth/register` | Register a user | 201 |
| POST | `/api/auth/login` | Authenticate and issue JWT | 200 |
| POST | `/api/tasks` | Create a task | 201 |
| GET | `/api/tasks` | Retrieve the authenticated user's tasks | 200 |
| GET | `/api/tasks/{id}` | Retrieve an individual task | 200 |
| PUT | `/api/tasks/{id}` | Update task details | 200 |
| PATCH | `/api/tasks/{id}/complete` | Update completion status | 200 |
| DELETE | `/api/tasks/{id}` | Delete a task | 204 |
| GET | `/api/tasks/search` | Retrieve semantically relevant tasks | 200 |

### Validation and error handling

Request validation is implemented using Jakarta Bean Validation.

Rules such as `@NotBlank`, `@Size` and `@Email` enforce input constraints before invalid requests reach business logic.

Exception handling is centralized through `@RestControllerAdvice` and Spring's `ResponseEntityExceptionHandler`.

This provides a consistent JSON error contract across validation failures, malformed requests, missing resources and unexpected server errors.

| Status | Meaning |
|---|---|
| 400 | Invalid request or validation failure |
| 401 | Missing, invalid or expired JWT; invalid login credentials |
| 404 | Resource does not exist or is not accessible to the authenticated user |
| 405 | Unsupported HTTP method |
| 409 | Duplicate email registration |
| 500 | Unexpected server-side failure |

---

## 6. Testing and Continuous Integration

Testing focuses on both expected application behaviour and security invariants.

The test suite covers:

- User registration and authentication.
- BCrypt password hashing.
- Invalid credentials and authentication failures.
- Task creation, retrieval, updating and deletion.
- Request validation and error responses.
- Resource ownership and cross-user access restrictions.
- Preservation of another user's task when an unauthorized modification is attempted.

JUnit 5 is used for automated tests, with Spring Boot integration testing and MockMvc for HTTP-level verification.

Mockito is used to isolate dependencies where appropriate.

The existing authentication and task integration tests use an in-memory H2 database.

### Continuous Integration

GitHub Actions executes the Maven verification workflow on every push.

The CI pipeline:

1. Checks out the repository.
2. Sets up Java 21.
3. Builds and verifies the application.
4. Executes the automated test suite.
5. Reports the build result through GitHub Actions.

This helps detect regressions as the application evolves.

---

## 7. Technology Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Backend framework | Spring Boot 3.3 |
| API | REST, HTTP |
| Security | Spring Security, JWT, BCrypt |
| Persistence | PostgreSQL, Spring Data JPA, Hibernate |
| Vector search | pgvector |
| Embeddings | Google Gemini |
| Validation | Jakarta Bean Validation |
| Testing | JUnit 5, Mockito, MockMvc, H2 |
| Build | Maven |
| Containerization | Docker, Docker Compose |
| CI | GitHub Actions |
| Backend hosting | Render |
| Database hosting | Neon |

---

## 8. Configuration and Deployment

The application is designed to keep deployment-specific configuration outside the source code.

Environment variables:

| Variable | Purpose |
|---|---|
| `DB_URL` | PostgreSQL JDBC connection URL |
| `DB_USER` | Database username |
| `DB_PASSWORD` | Database password |
| `JWT_SECRET` | JWT signing secret |
| `GEMINI_API_KEY` | Gemini API authentication |
| `PORT` | Application listening port |

The backend is deployed on Render, while Neon provides managed PostgreSQL storage with pgvector support.

The Gemini API key and other sensitive configuration values are supplied through the deployment environment rather than committed to the repository.

---
