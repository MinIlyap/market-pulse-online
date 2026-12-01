#!/bin/sh
set -eu

cd "$(dirname "$0")"
mvn --batch-mode --no-transfer-progress clean package
docker compose up --no-start --no-deps --no-build --force-recreate app
docker compose cp advanced/target/market-pulse.war app:/usr/local/tomcat/webapps/ROOT.war
exec docker compose start --wait app
