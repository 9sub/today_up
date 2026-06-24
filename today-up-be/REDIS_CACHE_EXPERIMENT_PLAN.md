# Redis Cache Experiment Plan

## Goal

Measure whether Redis caching improves repeated forecast API reads, and verify that cache stampede protection reduces duplicate backend recomputation when many requests hit the same expired key.

## Scope

Target endpoint:

```text
GET /api/card/course/{courseId}/forecast?startDateTime={dateTime}&altitudeCorrection={true|false}
```

Secondary endpoints, if time allows:

```text
GET /api/card/mountain
GET /api/card/mountain/{mountainId}/course
GET /api/card/course/{courseId}/packing-recommendation
```

Primary experiment dimensions:

```text
1. Cache disabled
2. Redis cache enabled, no stampede lock
3. Redis cache enabled, stampede lock enabled
```

## Hypothesis

For identical forecast requests, Redis cache should reduce:

```text
- API response latency
- DB query pressure
- API CPU work
- MySQL active work during repeated reads
```

With stampede protection enabled, concurrent cache misses for the same key should produce:

```text
- 1 lock winner recomputing the value
- N-1 requests waiting briefly and reading the populated cache
- fewer duplicate DB reads and recomputations at cache expiry
```

## Redis Design

### Cache Key

```text
course-forecast:{courseId}:{startDateTime}:{altitudeCorrection}
```

Example:

```text
course-forecast:122:2026-06-23T09:00:00:false
```

### TTL

Start with:

```text
300 seconds
```

For stampede testing, use a short TTL:

```text
10 seconds
```

### Stampede Lock Key

```text
lock:course-forecast:{courseId}:{startDateTime}:{altitudeCorrection}
```

Lock behavior:

```text
SET lockKey requestId NX PX 3000
```

Rules:

```text
- Lock winner recomputes and writes cache.
- Other requests sleep 50-100ms and retry cache read.
- If cache is still empty after bounded retries, either compute directly or return 503/429 for strict protection.
```

Recommended for demo:

```text
bounded wait -> cache retry -> direct compute fallback
```

This avoids failed user requests while still showing stampede protection logs.

## AI Call Optimization With Redis

Redis is also useful for optimizing AI-backed endpoints, especially when the response is expensive, deterministic enough for a short period, and likely to be requested repeatedly.

Current AI-related endpoint:

```text
GET /api/card/course/{courseId}/packing-recommendation?startDateTime={dateTime}&altitudeCorrection={true|false}
```

This endpoint builds a hiking packing recommendation from the selected course and forecast snapshots. When the AI provider is called every time, repeated identical requests can create unnecessary:

```text
- external AI API latency
- AI token/API cost
- dependency on upstream AI availability
- response variance for the same forecast context
```

Redis caching reduces those costs by storing successful AI recommendations and returning the cached recommendation for repeated equivalent requests.

### Existing AI Cache Key

The current packing recommendation cache uses a coarse time bucket to improve reuse:

```text
ai-packing:{courseId}:{yyyyMMdd}:{timeBucket}:{altitudeCorrection}
```

Example:

```text
ai-packing:175:20260623:morning:false
```

The `timeBucket` groups requests into:

```text
night / morning / afternoon / evening
```

This is intentional. Packing advice usually does not need minute-level uniqueness; it depends more on the course, date, broad time window, weather snapshot, and altitude correction mode. Coarser keys increase cache hit probability and reduce duplicate AI calls.

### Existing AI TTL

The AI packing recommendation cache uses:

```text
AI_PACKING_CACHE_TTL=PT4H
```

Default behavior:

```text
ai.packing.cache.ttl=${AI_PACKING_CACHE_TTL:PT4H}
```

A 4-hour TTL is a reasonable starting point because packing recommendations are not expected to change on every request, while still expiring often enough to reflect updated weather or forecast-derived context.

### Why Redis Helps AI Calls

Redis improves the AI-backed path differently from the forecast read path.

For forecast reads, Redis mainly reduces DB query pressure and response generation work.

For AI recommendations, Redis mainly reduces:

```text
- repeated external AI API calls
- tail latency caused by waiting for the AI provider
- token or request-based AI cost
- user-visible failures when the upstream AI provider is slow or unstable
```

This makes Redis valuable even if the DB is not the bottleneck. In AI-backed endpoints, the expensive dependency is the external model call, so a cache hit can avoid the slowest and most costly part of the request.

### AI Cache Policy

Recommended policy for AI recommendation caching:

```text
- Cache only successful AI responses.
- Do not cache fallback/static responses as if they were AI output.
- Use a TTL long enough to reduce repeated AI calls, but short enough to follow weather changes.
- Include inputs that materially change the recommendation in the key.
- Keep the key coarse where exact uniqueness is unnecessary.
```

Current implementation follows this direction by caching only responses whose `source` is `AI`.

### AI Metrics To Capture

To prove AI call optimization, capture these before/after Redis cache:

```text
- packing recommendation endpoint latency
- AI client request count
- AI client latency if observed through http_client_requests_seconds_*
- packing recommendation cache hit/miss count
- fallback count or AI generation failure count
```

Suggested PromQL examples:

```promql
rate(http_server_requests_seconds_count{uri="/api/card/course/{courseId}/packing-recommendation"}[1m])
```

```promql
rate(http_server_requests_seconds_sum{uri="/api/card/course/{courseId}/packing-recommendation"}[1m])
/
rate(http_server_requests_seconds_count{uri="/api/card/course/{courseId}/packing-recommendation"}[1m])
```

If the AI HTTP client is instrumented:

```promql
sum by (client_name, method, status) (
  rate(http_client_requests_seconds_count[1m])
)
```

### AI Experiment Matrix

| Mode | Redis AI Cache | Workload | Expected Result |
| --- | --- | --- | --- |
| AI cache cold | enabled | first identical request | one AI provider call, cache write |
| AI cache warm | enabled | repeated identical requests | low latency, no repeated AI provider calls |
| AI cache disabled | disabled | repeated identical requests | repeated AI provider calls and higher latency |
| AI provider failure | enabled with cached value | repeated identical request | cached response can still serve stable recommendations |

### AI Screenshot Story

For a demo, the most useful story is:

```text
1. First request creates an AI recommendation and writes Redis cache.
2. Repeated requests hit Redis.
3. AI external call count stays flat while API request count increases.
4. Packing recommendation latency drops after warm-up.
```

This complements the forecast cache experiment. Forecast cache demonstrates DB/load reduction, while AI recommendation cache demonstrates external API cost and latency reduction.

## Feature Flags

Use environment properties so the same build can run all experiment modes.

```text
REDIS_CACHE_ENABLED=false
REDIS_STAMPEDE_LOCK_ENABLED=false
REDIS_CACHE_TTL_SECONDS=300
```

Experiment modes:

```text
# A. Baseline
REDIS_CACHE_ENABLED=false
REDIS_STAMPEDE_LOCK_ENABLED=false

# B. Cache only
REDIS_CACHE_ENABLED=true
REDIS_STAMPEDE_LOCK_ENABLED=false

# C. Cache + stampede lock
REDIS_CACHE_ENABLED=true
REDIS_STAMPEDE_LOCK_ENABLED=true
```

## Metrics To Capture

Use Grafana screenshots before and after.

### API Metrics

Capture:

```text
- http_server_requests_seconds_count
- http_server_requests_seconds_sum
- http_server_requests_seconds_max
- p95 / p99 latency if histogram is available
- JVM CPU / process CPU
- API container CPU
```

Suggested PromQL:

```promql
rate(http_server_requests_seconds_count{uri="/api/card/course/{courseId}/forecast"}[1m])
```

```promql
rate(http_server_requests_seconds_sum{uri="/api/card/course/{courseId}/forecast"}[1m])
/
rate(http_server_requests_seconds_count{uri="/api/card/course/{courseId}/forecast"}[1m])
```

```promql
histogram_quantile(
  0.95,
  sum(rate(http_server_requests_seconds_bucket{uri="/api/card/course/{courseId}/forecast"}[1m])) by (le)
)
```

### MySQL Metrics

Capture:

```text
- MySQL query throughput
- MySQL connection count
- MySQL CPU if visible through container metrics
- MySQL command counters if exporter exposes them
```

Suggested PromQL examples:

```promql
rate(mysql_global_status_queries[1m])
```

```promql
mysql_global_status_threads_connected
```

### Redis Metrics

Capture:

```text
- Redis ops/sec
- cache hit count
- cache miss count
- lock acquired count
- lock wait count
- lock timeout/fallback count
```

If Redis exporter is not added, expose app counters through Micrometer:

```text
todayup_cache_hit_total
todayup_cache_miss_total
todayup_cache_lock_acquired_total
todayup_cache_lock_wait_total
todayup_cache_lock_fallback_total
```

## Logs To Add

Use structured, grep-friendly logs:

```text
cache=courseForecast result=hit key=...
cache=courseForecast result=miss key=...
cache=courseForecast lock=acquired key=...
cache=courseForecast lock=wait key=...
cache=courseForecast lock=fallback key=...
```

These logs are useful for screenshots and explaining behavior during the demo.

## Load Test Plan

### Test Data

Initialize DB:

```bash
cd today-up-be
docker compose -f docker-compose.dev.yml up -d --build
./scripts/init-local-data.sh
curl -X POST http://localhost:18081/api/dev/forecasts/seed-all
```

Target URL:

```bash
URL='http://localhost:18081/api/card/course/122/forecast?startDateTime=2026-06-23T09:00:00&altitudeCorrection=false'
```

### Warm-Up

```bash
curl -sS "$URL" >/dev/null
```

### Sequential Repeated Reads

Use when comparing baseline vs cache hit latency.

```bash
for i in $(seq 1 100); do
  curl -sS "$URL" >/dev/null
done
```

### Concurrent Reads

Use when testing stampede protection.

```bash
seq 1 100 | xargs -n1 -P50 -I{} curl -sS "$URL" >/dev/null
```

### Stampede Test

1. Set short TTL:

```text
REDIS_CACHE_TTL_SECONDS=10
```

2. Warm cache:

```bash
curl -sS "$URL" >/dev/null
```

3. Wait for expiry:

```bash
sleep 11
```

4. Fire concurrent requests:

```bash
seq 1 100 | xargs -n1 -P50 -I{} curl -sS "$URL" >/dev/null
```

Expected result with lock enabled:

```text
- 1 cache miss lock winner
- many lock wait events
- most requests return from cache after retry
- DB query spike lower than cache-only mode
```

## Experiment Matrix

| Mode | Cache | Stampede Lock | Workload | Expected Result |
| --- | --- | --- | --- | --- |
| Baseline | off | off | sequential 100 | highest average latency |
| Cache Hit | on | off | sequential 100 | lower latency after first request |
| Stampede Off | on | off | concurrent after TTL expiry | duplicate recomputation spike |
| Stampede On | on | on | concurrent after TTL expiry | one recomputation, lower DB spike |

## Grafana Screenshot Checklist

Capture these for each mode:

```text
1. API latency panel
2. API request throughput panel
3. API container CPU panel
4. MySQL query throughput panel
5. Redis/app cache hit/miss counter panel
6. Redis/app lock acquired/wait/fallback counter panel
```

Recommended screenshot naming:

```text
baseline-api-latency.png
cache-hit-api-latency.png
stampede-off-db-spike.png
stampede-on-db-spike.png
cache-counters.png
lock-counters.png
```

## Implementation Steps

1. Add Redis to `docker-compose.dev.yml`.
2. Add Spring Data Redis dependency.
3. Add Redis connection properties.
4. Implement a small cache service for JSON values.
5. Wrap course forecast read with cache-aside logic.
6. Add Redis lock for stampede protection.
7. Add Micrometer counters for hit/miss/lock behavior.
8. Run the experiment matrix.
9. Capture Grafana screenshots.
10. Write short result notes with before/after numbers.

## Result Template

```text
Baseline:
- avg latency:
- p95 latency:
- MySQL queries/sec:

Cache enabled:
- avg latency:
- p95 latency:
- cache hit ratio:
- MySQL queries/sec:

Stampede protection enabled:
- lock acquired:
- lock wait:
- fallback:
- MySQL spike reduction:
```
