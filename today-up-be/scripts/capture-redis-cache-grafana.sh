#!/usr/bin/env bash
set -euo pipefail

GRAFANA_URL="${GRAFANA_URL:-http://127.0.0.1:13000}"
GRAFANA_USER="${GRAFANA_USER:-admin}"
GRAFANA_PASSWORD="${GRAFANA_PASSWORD:-admin}"
OUT_DIR="${OUT_DIR:-build/reports/redis-cache-grafana}"
FROM="${FROM:-now-15m}"
TO="${TO:-now}"
WIDTH="${WIDTH:-1400}"
HEIGHT="${HEIGHT:-650}"
TZ_PARAM="${TZ_PARAM:-Asia%2FSeoul}"
DASHBOARD_UID="${DASHBOARD_UID:-redis-cache-experiment}"
DASHBOARD_SLUG="${DASHBOARD_SLUG:-redis-cache-experiment}"

mkdir -p "$OUT_DIR"

capture_panel() {
  local panel_id="$1"
  local filename="$2"
  local url="${GRAFANA_URL}/render/d-solo/${DASHBOARD_UID}/${DASHBOARD_SLUG}?orgId=1&panelId=${panel_id}&from=${FROM}&to=${TO}&width=${WIDTH}&height=${HEIGHT}&tz=${TZ_PARAM}"

  curl -fsS \
    -u "${GRAFANA_USER}:${GRAFANA_PASSWORD}" \
    "$url" \
    -o "${OUT_DIR}/${filename}"
}

capture_panel 1 "forecast-request-total.png"
capture_panel 2 "cache-hit-ratio-total.png"
capture_panel 3 "cache-event-totals.png"
capture_panel 4 "forecast-avg-latency-5m.png"
capture_panel 5 "forecast-api-latency.png"
capture_panel 6 "cache-events-5m.png"
capture_panel 7 "forecast-db-repository-calls-5m.png"
capture_panel 8 "mysql-commands-5m.png"
capture_panel 9 "ai-packing-request-total.png"
capture_panel 10 "ai-packing-cache-hit-ratio.png"
capture_panel 11 "ai-packing-events-5m.png"
capture_panel 12 "ai-packing-api-latency.png"
capture_panel 13 "forecast-lock-event-totals.png"
capture_panel 14 "forecast-lock-events-5m.png"

echo "Grafana screenshots saved to ${OUT_DIR}"
