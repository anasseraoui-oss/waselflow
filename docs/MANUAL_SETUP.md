# Manual setup

Two things are deliberately left to you: **Keycloak** (realm, clients, roles, mappers) and the
**Spring Kafka connection properties**. The code only reads them through the placeholders below.
Everything else (topics, consumers, serializers, compose) is in the repository.

Put the values in `.env` (copy `.env.example`; `.env` is git-ignored).

---

## 1. Keycloak

Keycloak runs in compose at **http://localhost:8180** (admin console login = `KEYCLOAK_ADMIN_USER` /
`KEYCLOAK_ADMIN_PASSWORD` from `.env`). Its issuer is pinned to `http://localhost:8180` (`KC_HOSTNAME`),
so tokens get the same `iss` whether the browser or a service asks.

### 1.1 Realm
Create a realm (name of your choice, referred to below as `<realm>`).

### 1.2 Roles
Create these **realm roles** (exact names, upper case):

| Role      | What it allows (business-core, step 1)                                             |
|-----------|------------------------------------------------------------------------------------|
| `ADMIN`   | everything                                                                         |
| `MANAGER` | create/update products, update/deactivate customers, cancel orders                 |
| `STAFF`   | read everything, create customers, create/edit/confirm/fulfill orders              |

Every user needs at least one of them; a token with no role gets 403 on every endpoint.

### 1.3 Clients

| Client ID (your choice) | Type                                     | Used by | Settings |
|-------------------------|------------------------------------------|---------|----------|
| web client, e.g. `waselflow-web` | OpenID Connect, **public**, Standard flow (Authorization Code) + **PKCE S256** | `web` | Valid redirect URIs: `http://localhost:3000/*`, `http://localhost:5173/*`; Web origins: `http://localhost:3000`, `http://localhost:5173`; Post logout redirect URIs: `http://localhost:3000/*`, `http://localhost:5173/*` |

The gateway and services are pure resource servers: they need **no client** of their own.
Scope requested by the web app: `openid profile`.

### 1.4 Token claims (protocol mappers) — required

Add both mappers to the web client (or to a client scope assigned to it as *Default*), with
**Add to access token = ON**:

| Claim name  | Type | Mapper type | Content | Notes |
|-------------|------|-------------|---------|-------|
| `tenant_id` | string, single value | *User Attribute* (attribute `tenant_id`) | a **UUID** | Tokens without a valid UUID `tenant_id` are rejected with 401. Set the `tenant_id` attribute on every user (declare it in *Realm settings → User profile* if user-profile is enabled). Users of the same company share the same UUID. |
| `roles`     | JSON array of strings | *User Realm Role* (multivalued ON, claim JSON type String) | e.g. `["ADMIN"]` | Must be a **top-level** claim named `roles` (not `realm_access.roles`). |

Optional: if you want an audience check, add an *Audience* mapper and set `KEYCLOAK_AUDIENCE` to that value.

### 1.5 Values to put in `.env`

| Variable | Value |
|----------|-------|
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8180/realms/<realm>` (must equal the `iss` claim) |
| `KEYCLOAK_JWK_SET_URI` | `http://keycloak:8080/realms/<realm>/protocol/openid-connect/certs` (inside compose). When running a service from the IDE use `http://localhost:8180/realms/<realm>/protocol/openid-connect/certs`. |
| `KEYCLOAK_AUDIENCE` | empty, or your audience value |
| `OIDC_AUTHORITY` | `http://localhost:8180/realms/<realm>` |
| `OIDC_CLIENT_ID` | the web client ID |

For `npm run dev`, put the last two in `web/public/config.js` (`oidcAuthority`, `oidcClientId`) or
in `web/.env.local` as `VITE_OIDC_AUTHORITY` / `VITE_OIDC_CLIENT_ID`.

---

## 2. Kafka

### 2.1 Connection (yours)

| Variable | Read as | Value with the bundled broker |
|----------|---------|-------------------------------|
| `KAFKA_BOOTSTRAP_SERVERS` | `spring.kafka.bootstrap-servers` in business-core, finance, network | `kafka:9092` inside compose, `localhost:9094` from the host/IDE |

Any other Spring Kafka connection property (security protocol, SASL, client id, ...) goes into the
service's `application.yml` under `spring.kafka.*` or as an environment variable
(`SPRING_KAFKA_PROPERTIES_SECURITY_PROTOCOL=...`). Serializers are **not** connection settings:
producers and consumers use Spring Boot's default `StringSerializer`/`StringDeserializer`, and the
value is the JSON `EventEnvelope` written by the outbox.

### 2.2 Topics

The `kafka-init` compose service creates them automatically (`docker/kafka/create-topics.sh`,
broker auto-creation is disabled). For another cluster, create them yourself:

| Topic | Partitions | Replication (local) | Key | Producer | Events |
|-------|-----------|---------------------|-----|----------|--------|
| `waselflow.core.customers.v1` | 3 | 1 | customerId | business-core | `CustomerCreated`, `CustomerUpdated` |
| `waselflow.core.orders.v1`    | 3 | 1 | orderId    | business-core | `OrderConfirmed`, `OrderCancelled`, `OrderFulfilled` |

Retention: 7 days. Topic names can be overridden with `KAFKA_TOPIC_CORE_CUSTOMERS` /
`KAFKA_TOPIC_CORE_ORDERS`.

### 2.3 Consumer group IDs

No consumer exists yet in step 1. Planned (created in later steps, one group per consumer):

| Group ID | Service | Topic(s) | Step |
|----------|---------|----------|------|
| `finance.order-events` | finance | `waselflow.core.orders.v1` | 2 |
| `finance.customer-events` | finance | `waselflow.core.customers.v1` | 2 |

---

## 3. Checklist

1. `cp .env.example .env` and choose the passwords.
2. `docker compose up -d keycloak postgres` and configure Keycloak (section 1).
3. Fill `KEYCLOAK_*`, `OIDC_*` and `KAFKA_BOOTSTRAP_SERVERS` in `.env`.
4. `docker compose up --build`.
5. Open http://localhost:3000, sign in with a user that has `tenant_id` + a role.
