#!/bin/sh
set -eu

if [ -n "${DATABASE_HOST:-}" ]; then
  : "${DATABASE_PORT:?DATABASE_PORT is required when DATABASE_HOST is set}"
  : "${DATABASE_NAME:?DATABASE_NAME is required when DATABASE_HOST is set}"
  : "${DATABASE_USER:?DATABASE_USER is required when DATABASE_HOST is set}"
  : "${DATABASE_PASSWORD:?DATABASE_PASSWORD is required when DATABASE_HOST is set}"
  export SPRING_DATASOURCE_URL="jdbc:postgresql://${DATABASE_HOST}:${DATABASE_PORT}/${DATABASE_NAME}"
  export SPRING_DATASOURCE_USERNAME="${DATABASE_USER}"
  export SPRING_DATASOURCE_PASSWORD="${DATABASE_PASSWORD}"
fi

exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar
