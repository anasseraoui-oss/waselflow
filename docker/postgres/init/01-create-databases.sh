#!/bin/sh
# One PostgreSQL server, one database + owner per service. Runs only on first start (empty volume).
set -eu

create_db() {
  db="$1"; user="$2"; password="$3"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<EOSQL
CREATE USER ${user} WITH PASSWORD '${password}';
CREATE DATABASE ${db} OWNER ${user};
REVOKE ALL ON DATABASE ${db} FROM PUBLIC;
EOSQL
}

create_db core_db core_user "${CORE_DB_PASSWORD}"
create_db finance_db finance_user "${FINANCE_DB_PASSWORD}"
create_db network_db network_user "${NETWORK_DB_PASSWORD}"
create_db keycloak_db keycloak_user "${KEYCLOAK_DB_PASSWORD}"
