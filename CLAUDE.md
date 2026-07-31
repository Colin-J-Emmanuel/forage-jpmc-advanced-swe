# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

Midas Core (`com.jpmc.midascore`) is a Spring Boot 3.2.5 / Java 17 Maven project built for the JPMorgan Chase
Advanced Software Engineering Forage program. It ingests transactions from Kafka, updates user balances in a
database, and exposes those balances over HTTP.

## Build & test commands

Use the Maven wrapper (no local Maven install required):

- Build: `./mvnw clean install`
- Run the app: `./mvnw spring-boot:run`
- Run all tests: `./mvnw test`
- Run a single test class: `./mvnw test -Dtest=TaskThreeTests`
- Run a single test method: `./mvnw test -Dtest=TaskThreeTests#task_three_verifier`

Tests are the mechanism by which each program task is completed — see below.

## Current state of the pom.xml

`pom.xml` currently declares **no dependencies** beyond inheriting `spring-boot-starter-parent`. The code
under `src/main` and `src/test` already references Spring Web, Spring Data JPA, Jakarta Persistence, Jackson,
Spring Kafka (+ `spring-kafka-test` for `@EmbeddedKafka`), Testcontainers' `commons-io` utility, SLF4J, and
JUnit 5 — none of which will resolve until the corresponding starters/dependencies are added. Adding the
missing dependencies is a prerequisite for the project to compile and for `TaskOneTests` to pass.

`application.yml` is currently empty. `KafkaProducer` requires a `general.kafka-topic` property, and the Kafka
consumer side (which reads that topic and updates balances) does not yet exist in `src/main` — building it is
part of the task work.

## Architecture

### `src/main/java/com/jpmc/midascore`

- `entity/UserRecord.java` — JPA entity (`@Entity`) representing a user with `id`, `name`, `balance`.
- `repository/UserRepository.java` — Spring Data `CrudRepository<UserRecord, Long>`.
- `component/DatabaseConduit.java` — thin wrapper around `UserRepository` used to persist `UserRecord`s.
- `foundation/Transaction.java` — DTO with `senderId`, `recipientId`, `amount`; the payload sent over Kafka.
- `foundation/Balance.java` — DTO with a single `amount` field; the payload returned by the balance HTTP endpoint.
- `MidasCoreApplication.java` — standard `@SpringBootApplication` entry point.

There is currently no Kafka consumer and no REST controller in `src/main` — the transaction-consumption
pipeline (Kafka topic → balance updates in the DB) and the `/balance` HTTP endpoint referenced by
`BalanceQuerier` are expected to be implemented as part of completing the tasks.

### `src/test/java/com/jpmc/midascore`

Two kinds of classes live here:

1. **Task verifiers** (`TaskOneTests` … `TaskFiveTests`): each is a `@SpringBootTest` that represents one
   program task. Later tasks add `@EmbeddedKafka` (an in-memory Kafka broker on `localhost:9092`) and
   `@DirtiesContext` to reset Spring context between tests. Each test seeds data/transactions and then either
   logs output to submit, or intentionally loops forever (`while (true) { Thread.sleep(...) }`) so you can
   attach a debugger and inspect state before manually killing the test.
2. **Test support components** (real `@Component` beans, autowired into the task tests):
   - `FileLoader` — reads a classpath file under `test_data/` and splits it into lines.
   - `UserPopulator` — reads user seed data (`test_data/lkjhgfdsa.hjkl`, format `name, balance`) and saves
     each as a `UserRecord` via `DatabaseConduit`.
   - `KafkaProducer` — parses a CSV transaction line (`senderId, recipientId, amount`) into a `Transaction`
     and publishes it to the `general.kafka-topic` topic.
   - `BalanceQuerier` — calls `GET http://localhost:33400/balance?userId={id}` and deserializes the response
     into `Balance`. Port `33400` is a separate service, not this Spring Boot app.

Test data files under `src/test/resources/test_data/` have deliberately obfuscated names; each `TaskNTests`
class hardcodes which file(s) it loads — check the test source itself to see which fixture belongs to which
task rather than guessing from the filename.

### `services/transaction-incentive-api.jar`

A separate, pre-built Spring Boot application (not part of this Maven build) that must be run alongside
`midas-core` for the later tasks — it is the counterpart service backing the `/balance` endpoint that
`BalanceQuerier` hits on port `33400`. Run it directly with `java -jar services/transaction-incentive-api.jar`;
do not attempt to unpack, decompile, or modify it.
