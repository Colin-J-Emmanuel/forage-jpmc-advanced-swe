# Midas
Project repo for the JPMC Advanced Software Engineering Forage program

# Midas Core — Event-Driven Transaction Processing Backend

A Spring Boot backend that ingests financial transactions from a Kafka stream, validates them against business rules, enriches them via an external incentive service, persists them to a relational database, and exposes account balances over a REST API.

This project was built as part of the **J.P. Morgan Chase Advanced Software Engineering** virtual experience program (Forage). The application scaffold was provided; the components described under **"What I built"** below were implemented from scratch.

---

## Overview

Midas Core is the backend of a hypothetical trading platform. Traders send money to one another; each transfer flows through the system as a *transaction*. The service is responsible for receiving those transactions reliably, deciding whether each one is valid, applying it to the appropriate account balances, recording an incentive reward, and making the resulting balances queryable.

The system demonstrates a complete, realistic backend data pipeline:

```
Kafka topic ──▶ Consumer ──▶ Validation & business logic ──▶ H2 database
(trader-updates)                      │                          ▲
                                      ▼                          │
                          External Incentive API          Balance REST API
                          (POST /incentive)               (GET /balance)
```

---

## Architecture

The application follows a layered design with clear separation of concerns. Each component has a single responsibility, and data crosses system boundaries through dedicated data-transfer objects.

| Layer | Responsibility |
|-------|----------------|
| **Listener** | Receives transactions from Kafka and delegates — no business logic |
| **Service** | Validates transactions, applies balance changes, orchestrates persistence and enrichment |
| **Conduits** | Isolate external systems (the database and the incentive API) behind dedicated components |
| **Repositories** | Spring Data JPA interfaces for database access |
| **Controller** | Exposes the balance query endpoint over HTTP |

A deliberate distinction is maintained between **entities** (objects mapped to database tables — `UserRecord`, `TransactionRecord`) and **DTOs** (objects that cross system boundaries over Kafka or HTTP — `Transaction`, `Balance`, `Incentive`). Entities model persistence; DTOs model transport. Translation between them happens in the service layer.

---

## Tech stack

- **Java 17**
- **Spring Boot 3.2.5** — application framework, dependency injection, autoconfiguration
- **Spring for Apache Kafka** — event streaming consumer/producer
- **Spring Data JPA** (Hibernate) — object-relational mapping and repositories
- **H2** — in-memory relational database
- **Spring Web** (embedded Tomcat) — REST controller
- **RestTemplate** — HTTP client for consuming the external incentive API
- **Maven** (via the Maven Wrapper) — build and dependency management
- **JUnit 5**, **Embedded Kafka**, **Testcontainers** — integration testing against in-memory infrastructure

---

## The transaction pipeline, task by task

The program was structured as five incremental tasks, each adding one stage to the pipeline.

**1 — Project setup.** Configured the build: pinned dependencies in `pom.xml`, added the configurable Kafka topic to `application.yml`, and verified the toolchain.

**2 — Kafka integration.** Implemented a consumer (`TransactionListener`) that subscribes to the `trader-updates` topic and deserializes incoming JSON messages into `Transaction` objects. Consumer and producer serialization were configured declaratively through Spring Boot autoconfiguration in `application.yml`, letting the framework supply the (test-provided, embedded) broker address rather than hardcoding it.

**3 — Database persistence.** Added a `TransactionService` holding the core business logic: a transaction is valid only if both the sender and recipient exist and the sender's balance covers the amount. Valid transactions update both balances and are recorded via a new `TransactionRecord` JPA entity that maintains `@ManyToOne` relationships to its sender and recipient. Invalid transactions are discarded with no database change.

**4 — External API integration.** Introduced an `IncentiveConduit` that posts each validated transaction to an external incentive service (`POST http://localhost:8080/incentive`) using `RestTemplate`, and receives an incentive amount in return. The incentive is added to the recipient's balance and recorded alongside the transaction — but, per the business rule, is *not* deducted from the sender (it is funded by the incentive program, not the sender).

**5 — REST controller.** Exposed a `GET /balance?userId=...` endpoint (`BalanceController`) on port 33400 that returns a user's balance as JSON, defaulting to zero for unknown users. This closes the loop: transactions enter via Kafka and balances leave via REST.

---

## What I built

The following components were implemented as part of the program (the surrounding scaffold — base entities, the provided DTOs, and the test harness — was supplied):

- `component/TransactionListener` — Kafka consumer, delegates to the service
- `component/TransactionService` — validation, balance mutation, orchestration
- `component/IncentiveConduit` — `RestTemplate` client for the external incentive API
- `component/BalanceController` — `GET /balance` REST endpoint
- `component/AppConfiguration` — `RestTemplate` bean registration
- `entity/TransactionRecord` — JPA entity with `@ManyToOne` sender/recipient relationships
- `foundation/Incentive` — DTO for the incentive API response
- `repository/TransactionRepository` — Spring Data repository for transaction records
- Kafka consumer/producer configuration and the balance endpoint port, in `application.yml`

---

## Running the project

**Prerequisites:** Java 17. (Maven is included via the wrapper; no separate install needed.)

The test suite uses an embedded Kafka broker and in-memory H2 database, so no external message broker or database installation is required. Tasks 4 and 5 additionally require the external incentive API to be running.

**Start the incentive API** (required for tasks 4 and 5), in its own terminal:

```bash
java -jar services/transaction-incentive-api.jar
```

> Note: the incentive API JAR is proprietary Forage material and is not included in this repository. See "Repository notes" below.

**Build and run the test suite:**

```bash
# Run a single task's tests
./mvnw -Dtest=TaskTwoTests test

# Build everything (skipping tests that require manual inspection)
./mvnw clean install -DskipTests
```

**Query a balance** once the application is running on port 33400:

```bash
curl "http://localhost:33400/balance?userId=5"
# → {"amount": 627.85}
```

---

## Key engineering concepts demonstrated

- **Event-driven architecture** — decoupling producers and consumers through a message queue for asynchronous, scalable communication
- **Layered design & single responsibility** — each class has one reason to change; external systems are isolated behind dedicated conduit components
- **Convention over configuration** — leaning on Spring Boot autoconfiguration and externalized `application.yml` settings rather than hardcoded, hand-built configuration
- **Serialization boundaries** — JSON serialization/deserialization on both the Kafka and HTTP boundaries, handled declaratively by the framework
- **Relational modeling with JPA** — entities, primary keys, and `@ManyToOne` foreign-key relationships
- **Consuming and exposing REST APIs** — acting as both an HTTP client (`RestTemplate`) and an HTTP server (`@RestController`)
- **Integration testing** — verifying behavior against embedded, in-memory infrastructure

---

## Repository notes

This repository contains original implementation work only. The Forage program's task instructions, course materials, model answers, and the proprietary incentive-API JAR are intentionally excluded from version control (see `.gitignore`) as they are the intellectual property of Forage / J.P. Morgan Chase.

---

## Acknowledgements

Built on the Midas Core scaffold provided by the J.P. Morgan Chase Advanced Software Engineering program on [Forage](https://www.theforage.com/). The transaction-processing pipeline, service logic, external integration, and REST endpoint are my own implementation.
