#!/bin/sh
set -eu

if [ -n "${POSTGRES_URL:-}" ]; then
  connection="${POSTGRES_URL#*://}"
  authority="${connection%%/*}"
  host_port="${authority##*@}"
  if [ "$authority" != "$host_port" ]; then
    url_userinfo="${authority%@*}"
    url_user="${url_userinfo%%:*}"
  else
    url_user=""
  fi
  database_path="${connection#*/}"
  database_name="${database_path%%\?*}"
  if [ "$host_port" != "${host_port#*:}" ]; then
    parsed_host="${host_port%:*}"
    parsed_port="${host_port##*:}"
  else
    parsed_host="$host_port"
    parsed_port=5432
  fi

  DATABASE_HOST="$parsed_host"
  DATABASE_PORT="$parsed_port"
  DATABASE_NAME="${POSTGRES_DATABASE:-$database_name}"
  DATABASE_USER="${url_user:-${POSTGRES_USER:?POSTGRES_USER is required when POSTGRES_URL has no username}}"
  DATABASE_PASSWORD="${POSTGRES_PASSWORD:?POSTGRES_PASSWORD is required when POSTGRES_URL is set}"
fi

if [ -n "${DATABASE_HOST:-}" ]; then
  : "${DATABASE_PORT:?DATABASE_PORT is required when DATABASE_HOST is set}"
  : "${DATABASE_NAME:?DATABASE_NAME is required when DATABASE_HOST is set}"
  : "${DATABASE_USER:?DATABASE_USER is required when DATABASE_HOST is set}"
  : "${DATABASE_PASSWORD:?DATABASE_PASSWORD is required when DATABASE_HOST is set}"
  export SPRING_DATASOURCE_URL="jdbc:postgresql://${DATABASE_HOST}:${DATABASE_PORT}/${DATABASE_NAME}?sslmode=require&prepareThreshold=0"
  export SPRING_DATASOURCE_USERNAME="${DATABASE_USER}"
  export SPRING_DATASOURCE_PASSWORD="${DATABASE_PASSWORD}"
  export SPRING_DATASOURCE_DRIVER_CLASS_NAME="org.postgresql.Driver"
  export DATABASE_PLATFORM="org.hibernate.dialect.PostgreSQLDialect"
  export SPRING_FLYWAY_ENABLED="true"
  export SPRING_JPA_HIBERNATE_DDL_AUTO="validate"
  export SEED_DEMO_DATA="false"
elif [ "${SPRING_PROFILES_ACTIVE:-}" = "vercel-demo" ]; then
  echo "PostgreSQL is required for the vercel-demo profile. Connect a persistent database and provide its POSTGRES_URL credentials." >&2
  exit 1
fi

exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar
