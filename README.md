# WaselFlow

Multi-tenant business platform: customers, catalog and sales orders (business-core), with finance,
partner network and an AI assistant added in later steps.

| Module | What | Port |
|--------|------|------|
| `common` | shared library: tenant context (JWT `tenant_id`), JWT roles, RFC 7807 errors, paging, transactional outbox/inbox, event contracts | – |
| `gateway` | Spring Cloud Gateway, validates the JWT, routes `/api/core/**`, `/api/finance/**`, `/api/network/**` | 8080 |
| `business-core` | customers, products, sales orders (+ AI module in step 4) | 8081 |
| `finance` | invoicing & payments (step 2) | 8082 |
| `network` | partner network (step 3) | 8083 |
| `web` | React + TypeScript + Vite + Tailwind, FR/AR with RTL | 3000 (5173 in dev) |

Stack: Java 21, Spring Boot 3.5, Maven, PostgreSQL 17 (one database per service), Flyway,
Kafka 3.9 (KRaft), Keycloak 26.

## Run locally

```bash
cp .env.example .env          # choose passwords, then follow docs/MANUAL_SETUP.md
docker compose up --build
```

- Web: http://localhost:3000 · Gateway: http://localhost:8080 · Keycloak: http://localhost:8180
- OpenAPI per service: http://localhost:8081/swagger-ui.html (8082, 8083 likewise)

## Develop

```bash
./mvnw verify                 # unit + Testcontainers integration tests (needs Docker)
cd web && npm ci && npm run dev
```

See [docs/PROGRESS.md](docs/PROGRESS.md) for status and decisions and
[docs/MANUAL_SETUP.md](docs/MANUAL_SETUP.md) for the Keycloak and Kafka values you provide.
