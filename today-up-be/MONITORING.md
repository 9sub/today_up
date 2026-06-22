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
