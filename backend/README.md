# CampusDesk Backend

CampusDesk is a campus help desk where students submit requests, staff resolve
them, and admins manage request categories. The backend uses Java 25, Spring
Boot, Spring Web MVC, Spring Data JPA with Hibernate, and PostgreSQL. The
current feature packages cover authentication and users, with API handlers
still under development.

## Run locally

Install JDK 25 and Docker with Compose. From this directory, create `.env`
from `.env.example` if you don't already have one. Set `url`, `username`,
and `password` to match your local PostgreSQL instance. Compose publishes
PostgreSQL on port `5432` by default.

```sh
docker compose up -d --wait postgres
./mvnw spring-boot:run
```

In IntelliJ, open `backend/pom.xml` as a Maven project, set the project SDK to
JDK 25, and run `BackendApplication`. With PostgreSQL running, use
`./mvnw test` to run the backend tests.

## Folder structure

Java code is **organized by feature**. Each package contains the classes its
feature needs. For example, `user/` contains the controller, service,
repository, and entity. Controllers handle HTTP requests, services contain
business logic, repositories provide database access, and entities describe
persisted data.

```text
backend/
├── src/main/java/in/campus/desk/backend/
│   ├── BackendApplication.java    Spring Boot entry point
│   ├── auth/                      Authentication controller and service
│   └── user/                      User controller, service, repository, and entity
├── src/main/resources/
│   ├── application.yaml           Application and database settings
│   └── db/changelog/              Directory for future Liquibase changelogs
├── src/test/java/                 Backend tests
├── compose.yaml                   Local PostgreSQL service
├── .env.example                   Template for local database settings
├── .mvn/ and mvnw                 Maven Wrapper configuration and launcher
└── pom.xml                        Dependencies and Maven plugin configuration
```

## Database schema

During early development, Hibernate applies local schema updates on startup
with `spring.jpa.hibernate.ddl-auto=update`. Liquibase dependencies and the
Maven plugin are configured, and Liquibase is disabled at application startup.

Once the first set of V1 workflows is stable, create an initial changelog
covering the current schema in `src/main/resources/db/changelog/`. Verify it
against an empty PostgreSQL database, then enable Liquibase and switch
Hibernate to `ddl-auto=validate`. Add later schema changes as new changesets
alongside the Java code that uses them.
