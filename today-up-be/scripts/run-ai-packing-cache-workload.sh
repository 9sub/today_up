#!/usr/bin/env bash
set -euo pipefail

API_URL="${API_URL:-http://localhost:18081}"
COURSE_ID="${COURSE_ID:-auto}"
START_DATE_TIME="${START_DATE_TIME:-2026-06-23T09:00:00}"
ALTITUDE_CORRECTION="${ALTITUDE_CORRECTION:-false}"
REQUESTS="${REQUESTS:-20}"
CONCURRENCY="${CONCURRENCY:-5}"
FLUSH_REDIS="${FLUSH_REDIS:-true}"

if [[ "$COURSE_ID" == "auto" ]]; then
  COURSE_ID="$(docker exec today-up-mysql mysql -N -B -utodayup -ptodayup_pw todayup -e 'SELECT id FROM course ORDER BY id LIMIT 1' 2>/dev/null)"
fi

URL="${API_URL}/api/card/course/${COURSE_ID}/packing-recommendation?startDateTime=${START_DATE_TIME}&altitudeCorrection=${ALTITUDE_CORRECTION}"

if [[ "$FLUSH_REDIS" == "true" ]]; then
  docker exec today-up-redis redis-cli FLUSHDB >/dev/null
fi

echo "Target: ${URL}"
echo "Warm-up request..."
curl -fsS "$URL" >/dev/null

echo "Sequential repeated requests..."
for _ in $(seq 1 5); do
  curl -fsS "$URL" >/dev/null
done

echo "Concurrent repeated requests: requests=${REQUESTS}, concurrency=${CONCURRENCY}"
seq 1 "$REQUESTS" | xargs -n1 -P "$CONCURRENCY" -I{} curl -fsS "$URL" >/dev/null

echo "Waiting for Prometheus scrape..."
sleep 20

echo "AI packing counters:"
curl -fsS 'http://localhost:19090/api/v1/query?query=todayup_ai_packing_events_total'
echo
