#!/usr/bin/env bash
set -e

echo "Building services sequentially to avoid RAM spikes..."
for svc in config-server discovery-server clinic-service appointment-service api-gateway; do
  echo ">>> Building $svc..."
  docker compose build "$svc"
done

echo ">>> Starting containers..."
docker compose up -d
docker compose ps
