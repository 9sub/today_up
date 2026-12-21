#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SOURCE_DIR="${TODAY_UP_INIT_SOURCE:-}"

cd "$ROOT_DIR"

if [[ "${1:-}" == "--generate" || "${1:-}" == "--generate-only" ]]; then
  if [[ -z "$SOURCE_DIR" ]]; then
    echo "TODAY_UP_INIT_SOURCE must point to the raw init data directory when using ${1}." >&2
    exit 1
  fi

  python3 tools/build_local_init_data.py --source "$SOURCE_DIR" --repo "$ROOT_DIR"
  # 코스 자료가 바뀌었으니 코스마다 최고점도 다시 계산한다. 높이 자료를 받으려면 인터넷이 필요하다.
  python3 tools/build_course_highest_points.py --repo "$ROOT_DIR"
  # 특보구역 연결은 읍면동 경계 파일이 따로 있어야 해서 여기서 만들지 않는다.
  echo "코스 경로가 바뀌었으면 tools/build_course_warning_regions.py도 실행하세요. 방법은 그 파일 첫머리에 있습니다."

  if [[ "${1:-}" == "--generate-only" ]]; then
    exit 0
  fi
fi

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-13306}"
DB_NAME="${DB_NAME:-todayup}"
DB_USER="${DB_USER:-todayup}"
DB_PASSWORD="${DB_PASSWORD:-todayup_pw}"

if ! command -v mysql >/dev/null 2>&1; then
  echo "mysql client is required. Install it or run this through a MySQL-capable shell." >&2
  exit 1
fi

mysql --default-character-set=utf8mb4 \
  -h "$DB_HOST" \
  -P "$DB_PORT" \
  -u "$DB_USER" \
  "-p$DB_PASSWORD" \
  "$DB_NAME" < initdb/99_all.sql

echo "Local init data loaded into ${DB_NAME} at ${DB_HOST}:${DB_PORT}."
