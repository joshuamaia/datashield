#!/bin/bash
# Runs once, when the volume is created. Three separate accounts, none of them superuser:
#   datashield      owns the schema and runs the migrations
#   datashield_app  used by the application: no DDL, and audit events can only be inserted and read
#   keycloak        owns its own database
set -euo pipefail
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" \
  -v owner_password="$DB_OWNER_PASSWORD" -v app_password="$DB_APP_PASSWORD" -v keycloak_password="$KEYCLOAK_DB_PASSWORD" <<'SQL'
create role datashield login password :'owner_password';
create role datashield_app login password :'app_password';
create role keycloak login password :'keycloak_password';
create database datashield owner datashield;
create database keycloak owner keycloak;
revoke connect on database datashield from public;
revoke connect on database keycloak from public;
grant connect on database datashield to datashield_app;
SQL
