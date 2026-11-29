# Progress

## Status

| Step | Scope | State | Tag |
|------|-------|-------|-----|
| 1 | Foundation + business-core | **done** | `v0.1-foundation` |
| 2 | finance | next | `v0.2-finance` |
| 3 | network | – | |
| 4 | AI module (in business-core) | – | |
| 5 | frontend | – | |
| 6 | hardening | – | |

> **Source documents missing.** `docs/AI_ARCHITECTURE.md` and `docs/PRODUCT_FOUNDATION.md` were not
> available when step 1 was built, so the business-core domain below was decided from the plan
> (Moroccan SMEs, MAD, FR/AR). They must be added to `docs/` later; when they are, compare them with
> the "Decisions" section and adjust in the next step.

---

## Step 1 — Foundation + business-core (done)

### Delivered
- **Maven monorepo**: parent (Spring Boot 3.5.16, Spring Cloud 2025.0.3, springdoc 2.8.17), Maven wrapper 3.9.16.
- **common** (auto-configured library):
  - `TenantContext`: the tenant comes only from the JWT `tenant_id` claim; `Actor` = tenant + `sub`.
  - JWT resource server: issuer check, a UUID `tenant_id` is required (validator → 401), roles come from the `roles` claim (→ `ROLE_*`), optional audience check.
  - RFC 7807 errors with a stable `code` (`not_found`, `validation_failed` + `errors[]`, `forbidden`, `concurrent_modification`, business rule codes...), plus 401/403 from the security filter chain in the same format.
  - `PageResponse`, `TenantSpecifications`, `Money` (scale 2, HALF_UP, MAD).
  - Transactional **outbox** (`outbox_event`, publisher with `FOR UPDATE SKIP LOCKED`, ordered, retries, 7-day cleanup) and **inbox** (`inbox_message`, idempotent per consumer).
  - Event contracts `CoreEvents` (CustomerCreated/Updated, OrderConfirmed/Cancelled/Fulfilled).
  - Test jar: `TestcontainersConfiguration` (PostgreSQL 17 + Kafka 3.9.1), `TestJwts`.
- **business-core**:
  - Customers: COMPANY (requires a 15-digit ICE) / INDIVIDUAL; ICE unique per tenant; search; deactivate.
  - Products: SKU unique per tenant (case-insensitive), price ≥ 0 with 2 decimals, Moroccan VAT rates 0/7/10/14/20.
  - Sales orders: DRAFT → CONFIRMED → FULFILLED, cancel from DRAFT/CONFIRMED (a confirmed order needs a reason and the MANAGER role); per-line discount; line pricing rounded HALF_UP; price/VAT snapshots; per-tenant numbers `SO-YYYY-NNNNNN`; optimistic locking (`version`).
  - Events through the outbox: customer events, OrderConfirmed (full snapshot for invoicing), OrderCancelled (only if it was confirmed), OrderFulfilled.
  - Composite FKs `(tenant_id, id)`, so the database itself prevents references across tenants.
- **finance / network**: runnable skeletons (security, errors, outbox/inbox tables, OpenAPI) — no business endpoints until steps 2/3.
- **gateway**: JWT validation (same tenant rule), routes with path rewrite `/api/core/x → /api/x`, 401/403 as problem+json, everything outside `/api/**` and health is denied.
- **web shell**: Keycloak login (Authorization Code + PKCE, `oidc-client-ts`), FR/AR switch with `dir="rtl"`, API client that parses RFC 7807, read-only customers list, runtime `config.js`.
- **docker-compose**: postgres (one DB + user per service, plus keycloak_db), kafka (KRaft) + `kafka-init` (topics), keycloak, 4 Java services, web (nginx proxies `/api` → gateway).
- **CI** `.github/workflows/ci.yml`: Maven verify with Testcontainers (Java 21), web lint/test/build (Node 20), `docker compose config`.

### Tests
- Unit: tenant claim validator, roles converter, audience validator, money rounding, order pricing, order lifecycle, catalog/customer rules; web: API client, i18n/RTL.
- Integration (Testcontainers): problem format and security (common), outbox→Kafka and inbox deduplication, **tenant isolation** (read/list/update/transition/references across tenants, a tenant ID in the body is ignored), order flow with Kafka events, roles, conflicts, sequential numbering, service startup + migrations (finance, network), gateway routing.

### Decisions
| # | Decision | Why |
|---|----------|-----|
| D1 | Spring Boot **3.5.16** (last 3.x line; 4.x exists but the brief says 3.x) + Spring Cloud 2025.0.3 | latest stable 3.x |
| D2 | Base package `com.waselflow.<module>`; version 0.1.0-SNAPSHOT | – |
| D3 | `TenantContext.requireTenantId()` is called in controllers and passed **explicitly** to services; services never read the security context | Kafka consumers can call the same services with the event's tenant |
| D4 | Every repository method/specification includes `tenantId`; records of another tenant answer **404** (never 403) | does not reveal that the record exists |
| D5 | Composite FKs `(tenant_id, id)` | defense in depth at the database level |
| D6 | Roles `ADMIN`, `MANAGER`, `STAFF` (claim `roles`, top level) | simple RBAC; mapping in MANUAL_SETUP |
| D7 | Outbox and inbox written with `JdbcTemplate` (JSONB), not JPA entities | simpler, and lets the publisher claim rows with `SKIP LOCKED` |
| D8 | Kafka value = JSON `EventEnvelope` string (Spring Boot default String serializers), key = aggregate id | no schema registry needed; ordering per aggregate |
| D9 | Topics `waselflow.<service>.<aggregate>.v1`, 3 partitions, auto-create disabled, created by `kafka-init` | explicit topics |
| D10 | The gateway does **not** depend on `common` (reactive vs servlet); it duplicates the 10-line tenant validator | avoids pulling JPA/Kafka/servlet into the gateway |
| D11 | Services validate the JWT themselves too (the gateway only rejects early) | zero trust between components |
| D12 | No CORS: nginx (`:3000`) and Vite (`:5173`) proxy `/api` to the gateway | same origin, less configuration |
| D13 | Order numbers are given at draft creation, per tenant and per year (Africa/Casablanca); gaps from cancelled drafts are acceptable for sales orders (invoices in finance will be gap-free) | – |
| D14 | Rounding: per line, HALF_UP to 2 decimals; order totals = sum of the rounded lines | the invoice total equals the sum of its printed lines |
| D15 | OrderCancelled is published only for orders that were confirmed | drafts were never seen downstream |
| D16 | Missing Keycloak/Kafka values → the service refuses to start with an explicit message (compose does not mark them `:?` required, so Keycloak can start before the realm exists) | clear failure |
| D17 | web: no router library yet (two views); runtime config through `/config.js` written by the container entrypoint | one image for every environment |
| D18 | Frontend tooling pinned to Node-20-compatible majors (Vite 7, Vitest 3, ESLint 10, TS 5.9) | CI on Node 20 as requested |
| D19 | Testcontainers images = the same as compose (postgres:17-alpine, apache/kafka:3.9.1) | parity |
| D20 | Every published host port can be overridden in `.env` (`GATEWAY_HOST_PORT`, `WEB_HOST_PORT`, ...); Keycloak's `KC_HOSTNAME` follows `KEYCLOAK_HOST_PORT` | on the dev machine 8080 is taken by an Oracle listener (TNSLSNR) |

### Verified
- `./mvnw verify`: all unit and integration tests green (common 11 IT + unit, gateway 5, business-core 19 unit + 12 IT, finance 3, network 3).
- `web`: lint, 6 tests, production build green.
- `docker compose up --build` (with `GATEWAY_HOST_PORT=8088` locally): all services healthy, topics created by `kafka-init`, gateway and nginx `/api` return the RFC 7807 401 without a token, Keycloak issuer `http://localhost:8180/realms/...`.
- Not verified end to end with a real Keycloak token: it needs the realm you configure (manual boundary).

### How to run
```bash
cp .env.example .env            # passwords + MANUAL SETUP values
docker compose up --build       # web :3000, gateway :8080, keycloak :8180
./mvnw verify                   # all backend tests (Docker required)
cd web && npm ci && npm test && npm run dev
```

### What you must do manually (see docs/MANUAL_SETUP.md)
1. Keycloak: create the realm, the roles `ADMIN`/`MANAGER`/`STAFF`, a public web client (PKCE), and the mappers `tenant_id` (user attribute, UUID) and `roles` (realm roles, top-level, multivalued) on the access token; give users the `tenant_id` attribute.
2. `.env`: `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`, (optional) `KEYCLOAK_AUDIENCE`, `OIDC_AUTHORITY`, `OIDC_CLIENT_ID`.
3. Kafka: `KAFKA_BOOTSTRAP_SERVERS` (+ any security properties if you don't use the bundled broker).
4. Add `docs/AI_ARCHITECTURE.md` and `docs/PRODUCT_FOUNDATION.md`.
