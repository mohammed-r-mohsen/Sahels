#!/usr/bin/env bash
set -euo pipefail
echo "=== Sahels Research Benchmark Runner (Linux/macOS) ==="

export RATE_LIMIT_PER_MIN=2000
docker compose up -d api-gateway >/dev/null
sleep 5

echo "[1/4] Capturing idle container memory..."
IDLE_STATS=$(docker stats --no-stream --format "{{.Name}},{{.MemUsage}},{{.MemPerc}},{{.CPUPerc}}")

echo "[2/4] Running k6 load test..."
if command -v k6 >/dev/null 2>&1; then
  k6 run k6-load-test.js
else
  docker run --rm -i --network host -v "$PWD:/work" -w /work grafana/k6 run -e BASE_URL=http://localhost:8080 k6-load-test.js
fi

echo "[3/4] Capturing post-load memory and gateway metrics..."
LOAD_STATS=$(docker stats --no-stream --format "{{.Name}},{{.MemUsage}},{{.MemPerc}},{{.CPUPerc}}")
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username":"clinic1","password":"1234","clinicId":1}' | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
QUALITY=$(curl -s http://localhost:8080/api/metrics/quality -H "Authorization: Bearer $TOKEN")
BENCH=$(curl -s http://localhost:8080/api/research/benchmark -H "Authorization: Bearer $TOKEN")

cat > research-report.md <<EOF
# Sahels Empirical Research Benchmark Report
Generated: $(date -Iseconds)

## 1. Container Memory Footprint (Limit Total: 988 MB <= 1000 MB)
### Idle State
$IDLE_STATS

### Post-Load State
$LOAD_STATS

## 2. Gateway Quality Metrics
$QUALITY

## 3. Research Benchmark Snapshot
$BENCH
EOF

unset RATE_LIMIT_PER_MIN
docker compose up -d api-gateway >/dev/null
echo "Done! Saved to research-report.md and benchmark-results.json"
