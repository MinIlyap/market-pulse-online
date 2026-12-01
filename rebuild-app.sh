#!/bin/sh
set -eu

cd "$(dirname "$0")"
mvn --batch-mode --no-transfer-progress package
exec docker compose -f compose.yaml -f docker/compose.live.yaml up \
    -d --no-deps --no-build --force-recreate --wait app
