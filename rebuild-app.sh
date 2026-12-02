#!/bin/sh
set -eu

cd "$(dirname "$0")"
if [ ! -s advanced/target/market-pulse.war ]; then
    echo "WAR не найден. Соберите его командой mvn clean package из корня проекта." >&2
    exit 1
fi

exec docker compose up -d --build --no-deps app
