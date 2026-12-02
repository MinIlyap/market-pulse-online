#!/bin/sh
set -eu

cd "$(dirname "$0")"
war=advanced/target/market-pulse.war
webapps=docker/webapps
if [ ! -s "$war" ]; then
    echo "WAR не найден. Соберите его командой mvn clean package из корня проекта." >&2
    exit 1
fi

staged_war=$(mktemp "$webapps/.ROOT.XXXXXX")
trap 'rm -f "$staged_war"' EXIT
cp "$war" "$staged_war"
chmod 644 "$staged_war"
mv -f "$staged_war" "$webapps/ROOT.war"

exec docker compose up -d
