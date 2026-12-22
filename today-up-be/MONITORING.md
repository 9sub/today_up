# Monitoring

Docker compose dev stack includes Prometheus, Grafana, MySQL exporter, and cAdvisor.

## Start

```bash
docker compose -f docker-compose.dev.yml up -d --build
```

Worker still requires `KMA_API_KEY` unless you override the worker startup for local tests.

## URLs

- API: `http://localhost:18081`
- Worker actuator: `http://localhost:18082/actuator/prometheus`
- Prometheus: `http://localhost:19090`
- Grafana: `http://localhost:13000` (`admin` / `admin` by default)
- MySQL exporter: `http://localhost:19104/metrics`
- cAdvisor: `http://localhost:18080`

## Metrics Covered

- JVM heap/non-heap: `jvm_memory_used_bytes`, `jvm_memory_committed_bytes`, `jvm_memory_max_bytes`
- API/worker HTTP server: `http_server_requests_seconds_*`
- External API calls through observed `RestClient`: `http_client_requests_seconds_*`
- DB pool: `hikaricp_connections_*`
- MySQL server: `mysql_global_status_*`
- Container memory/CPU: `container_memory_usage_bytes`, `container_cpu_usage_seconds_total`

If cAdvisor cannot read Docker Desktop container stats on macOS, restart Docker Desktop and then restart only cAdvisor:

```bash
docker compose -f docker-compose.dev.yml up -d cadvisor
```

## Grafana

Provisioning is under `monitoring/grafana/provisioning`.

The default dashboard is `Today Up / Today Up Overview` and contains:

- JVM heap used
- Container memory
- DB pool usage
- HTTP server request rate
- External API request rate and p95 latency
- MySQL activity
- JDBC connections

## Redis Cache Experiment

Redis 캐시를 끄고 켠 상태에서 같은 코스 예보를 101번 요청해 DB 조회 횟수를 비교합니다. 명령은 모두 프로젝트 루트에서 PowerShell로 실행합니다.

1. 캐시를 끄고 API 서버를 새로 띄웁니다. 그래프는 서버를 켠 뒤의 누적 횟수라서 새로 띄워야 0부터 셉니다. http://localhost:18081/actuator/health 에 `UP`이 나올 때까지 기다립니다.

   ```powershell
   $env:REDIS_CACHE_ENABLED="false"; docker compose up -d --no-deps --force-recreate api
   ```

2. 요청을 보냅니다. `START`는 예보가 있는 앞으로의 시각으로 바꿉니다. 약 30초 걸립니다.

   ```powershell
   Get-Content today-up-be/scripts/forecast-load.js | docker run --rm -i --network today_up_default -e COURSE_ID=1078 -e START=2026-12-23T07:00:00 grafana/k6:1.8.0 run -
   ```

3. 15초쯤 뒤 Grafana의 `Today Up / Redis Cache Experiment`에서 `Forecast DB Repository Calls Total`을 봅니다.

4. 캐시를 켜고 2, 3번을 되풀이합니다. 켠 상태로 다시 잴 때는 5분을 기다리거나 `START`를 바꿔야 첫 요청이 DB를 읽습니다.

   ```powershell
   $env:REDIS_CACHE_ENABLED="true"; docker compose up -d --no-deps --force-recreate api
   ```

5. 끝나면 기본값으로 되돌립니다.

   ```powershell
   Remove-Item Env:REDIS_CACHE_ENABLED; docker compose up -d --no-deps --force-recreate api
   ```

측정하는 동안 화면에서 코스 예보를 열면 그 조회도 함께 세어집니다. 이름에 `5m`이 붙은 패널은 최근 5분 합계의 추정치라 실제 횟수와 조금 다르고, 요청이 끝나고 5분이 지나면 0으로 내려갑니다. 횟수는 `Total` 패널로 비교합니다.
