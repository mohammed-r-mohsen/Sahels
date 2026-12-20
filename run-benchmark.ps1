$ErrorActionPreference = "Stop"
Write-Host "=== Sahels Research Benchmark Runner (Windows) ===" -ForegroundColor Cyan

# 1. Raise rate limit temporarily so k6 measures true latency & throughput
$env:RATE_LIMIT_PER_MIN = "2000"
docker compose up -d api-gateway | Out-Null
Start-Sleep -Seconds 5

# 2. Capture idle memory usage
Write-Host "[1/4] Capturing idle container memory (docker stats)..."
$idleStats = docker stats --no-stream --format "{{.Name}},{{.MemUsage}},{{.MemPerc}},{{.CPUPerc}}"

# 3. Run k6 load test (uses local k6 if installed, otherwise grafana/k6 Docker image)
Write-Host "[2/4] Running k6 load test (H1 Isolation + H2 P95)..."
if (Get-Command k6 -ErrorAction SilentlyContinue) {
    k6 run k6-load-test.js
} else {
    docker run --rm -i --network host -v "${PWD}:/work" -w /work grafana/k6 run -e BASE_URL=http://localhost:8080 k6-load-test.js
}

# 4. Capture under-load memory & gateway benchmark metrics
Write-Host "[3/4] Capturing post-load container memory & gateway metrics..."
$loadStats = docker stats --no-stream --format "{{.Name}},{{.MemUsage}},{{.MemPerc}},{{.CPUPerc}}"
$login = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/auth/login" -ContentType "application/json" -Body '{"username":"clinic1","password":"1234","clinicId":1}'
$headers = @{ Authorization = "Bearer $($login.token)" }
$bench = Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/research/benchmark" -Headers $headers
$quality = Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/metrics/quality" -Headers $headers

# 5. Generate research-report.md
Write-Host "[4/4] Generating research-report.md..."
$report = @"
# Sahels Empirical Research Benchmark Report
Generated: $(Get-Date -Format "yyyy-MM-dd HH:mm:ss")

## 1. Container Memory Footprint (Limit Total: 988 MB <= 1000 MB)
### Idle State
$($idleStats -join "`n")

### Post-Load State
$($loadStats -join "`n")

## 2. Gateway Quality & Isolation Metrics
- Total Requests Checked (H1): $($quality.totalRequests)
- Cross-Tenant Leaks Blocked: $($quality.crossTenantBlocked)
- Leak Rate (H1): $($quality.leakRatePercent)%
- P95 Latency (H2): $($quality.p95LatencyMs) ms
- Rate-Limited Requests: $($quality.rateLimited)

## 3. Research Benchmark Snapshot
$($bench | ConvertTo-Json -Depth 4)
"@
$report | Out-File -Encoding utf8 "research-report.md"

# Restore default rate limit
Remove-Item Env:RATE_LIMIT_PER_MIN -ErrorAction SilentlyContinue
docker compose up -d api-gateway | Out-Null

Write-Host "Done! Results saved to research-report.md and benchmark-results.json" -ForegroundColor Green
