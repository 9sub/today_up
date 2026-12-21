#!/usr/bin/env python3
"""코스마다 가장 높은 지점을 정해 initdb/04_course_highest_points.sql로 만든다.

- 코스 경로가 정상 좌표에서 SUMMIT_RADIUS_KM 안을 지나면 정상을 최고점으로 쓴다.
  정상 좌표는 기상청 산악예보 응답의 위도·경도이고(build_local_init_data.MOUNTAIN_LOCATION),
  높이는 mountain.altitude를 쓴다.
- 지나지 않으면 경로 점마다 높이를 받아 가장 높은 점을 쓴다.
  높이는 OpenTopoData의 SRTM 30m 지형 자료에서 받는다(요청 1초에 1번, 한 번에 100개, 하루 1,000번).
  받은 높이는 --cache 파일에 저장해 두고, 다시 실행할 때는 없는 점만 요청한다.

경로가 최고점 뒤에 산 아래로 내려가는지도 정한다(순환·종주 코스).
- 경로 끝 높이가 출발점과 최고점 높이의 가운데보다 낮으면, 최고점 뒤 남은 경로를 하산 길로 본다.
  이때 하산 길에서 다시 오르는 높이(능선의 오르내림)를 더해 둔다.
- 아니면 경로 전체가 오르는 길이고, 같은 길로 내려온다고 본다.

입력은 initdb/03_courses_and_points.sql이고, 결과는 initdb/04_course_highest_points.sql이다.
"""
import argparse
import json
import math
import re
import time
import urllib.error
import urllib.request
from pathlib import Path

from build_local_init_data import MOUNTAIN_LOCATION, nfc, sql_quote

SUMMIT_RADIUS_KM = 0.5
ELEVATION_URL = "https://api.opentopodata.org/v1/srtm30m"
ELEVATION_BATCH = 100
EARTH_RADIUS_KM = 6371.0
# 하산 길의 오르내림은 이 간격으로 높이를 뽑아 센다.
CLIMB_SAMPLE_KM = 0.1
# 지형 자료의 작은 흔들림을 오르막으로 세지 않도록, 이만큼 이상 오른 것만 센다.
CLIMB_THRESHOLD_M = 20.0

POINT_PATTERN = re.compile(r"\((\d+\.\d+),\s*(\d+\.\d+),\s*@course_id")
NAME_PATTERN = re.compile(r"SELECT\s+'((?:[^']|'')+)'")
CODE_PATTERN = re.compile(r"WHERE\s+m\.code\s*=\s*(\d+)")


def distance_km(lat1, lon1, lat2, lon2):
    p1 = math.radians(lat1)
    p2 = math.radians(lat2)
    dp = p2 - p1
    dl = math.radians(lon2 - lon1)
    h = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * EARTH_RADIUS_KM * math.atan2(math.sqrt(h), math.sqrt(1 - h))


def parse_courses(path: Path):
    """03_courses_and_points.sql에서 (산 코드, 코스 이름, [(위도, 경도), ...])를 읽는다."""
    text = nfc(path.read_text(encoding="utf-8"))
    courses = []
    for block in re.split(r"(?=-- Insert course:)", text):
        if "-- Insert course:" not in block:
            continue
        name = NAME_PATTERN.search(block)
        code = CODE_PATTERN.search(block)
        points = [(float(lat), float(lon)) for lon, lat in POINT_PATTERN.findall(block)]
        if not name or not code or not points:
            continue
        courses.append({
            "code": int(code.group(1)),
            "name": name.group(1).replace("''", "'"),
            "points": points,
        })
    return courses


def point_key(lat, lon):
    return f"{lat:.7f},{lon:.7f}"


def fetch_elevations(points, cache_path: Path):
    cache = json.loads(cache_path.read_text(encoding="utf-8")) if cache_path.exists() else {}
    missing = sorted({point_key(lat, lon) for lat, lon in points} - cache.keys())
    print(f"Elevation: {len(points)} points, {len(missing)} not cached", flush=True)

    for start in range(0, len(missing), ELEVATION_BATCH):
        batch = missing[start:start + ELEVATION_BATCH]
        url = f"{ELEVATION_URL}?locations=" + "|".join(batch)
        elevations = None
        for attempt in range(8):
            try:
                with urllib.request.urlopen(url, timeout=40) as response:
                    elevations = [result["elevation"] for result in json.load(response)["results"]]
                break
            except urllib.error.HTTPError as error:
                # 429는 요청 한도. 잠시 기다렸다가 다시 보낸다.
                time.sleep(60 if error.code == 429 else 10)
            except OSError:
                time.sleep(10)
        if elevations is None or len(elevations) != len(batch):
            raise RuntimeError(f"Elevation request failed for points {start}..{start + len(batch)}")
        cache.update(zip(batch, elevations))
        cache_path.parent.mkdir(parents=True, exist_ok=True)
        cache_path.write_text(json.dumps(cache), encoding="utf-8")
        print(f"  fetched {start + len(batch)}/{len(missing)}", flush=True)
        time.sleep(1.5)

    return cache


def cumulative_km(points):
    total = [0.0]
    for previous, current in zip(points, points[1:]):
        total.append(total[-1] + distance_km(*previous, *current))
    return total


def sample_indices(cumulative, start_index):
    """start_index부터 경로 끝까지 CLIMB_SAMPLE_KM마다 한 점씩 고른다(끝 점 포함)."""
    indices = [start_index]
    for index in range(start_index + 1, len(cumulative)):
        if cumulative[index] - cumulative[indices[-1]] >= CLIMB_SAMPLE_KM:
            indices.append(index)
    if indices[-1] != len(cumulative) - 1:
        indices.append(len(cumulative) - 1)
    return indices


def climb_m(heights):
    """높이 목록에서 다시 오른 높이의 합. CLIMB_THRESHOLD_M보다 작은 오르내림은 무시한다."""
    total = 0.0
    low = heights[0]
    high = heights[0]
    climbing = False
    for height in heights[1:]:
        if climbing:
            if height > high:
                high = height
            elif high - height >= CLIMB_THRESHOLD_M:
                total += high - low
                climbing = False
                low = height
        else:
            if height < low:
                low = height
            elif height - low >= CLIMB_THRESHOLD_M:
                climbing = True
                high = height
    if climbing:
        total += high - low
    return total


def build(repo: Path, cache_path: Path):
    initdb = repo / "initdb"
    courses = parse_courses(initdb / "03_courses_and_points.sql")

    for course in courses:
        summit_lat, summit_lon = (float(value) for value in MOUNTAIN_LOCATION[course["code"]])
        course["summit"] = (summit_lat, summit_lon)
        course["summit_distance_km"] = min(
            distance_km(lat, lon, summit_lat, summit_lon) for lat, lon in course["points"]
        )
        course["passes_summit"] = course["summit_distance_km"] <= SUMMIT_RADIUS_KM

    off_summit_points = [point for course in courses if not course["passes_summit"] for point in course["points"]]
    elevations = fetch_elevations(off_summit_points, cache_path)

    # 최고점이 경로의 몇 번째 점인지, 출발부터 거기까지 몇 km인지 정한다.
    for course in courses:
        points = course["points"]
        if course["passes_summit"]:
            summit = course["summit"]
            course["highest_index"] = min(range(len(points)), key=lambda i: distance_km(*points[i], *summit))
        else:
            measured = [i for i in range(len(points)) if elevations[point_key(*points[i])] is not None]
            course["highest_index"] = max(measured, key=lambda i: elevations[point_key(*points[i])])
        course["cumulative"] = cumulative_km(points)
        course["distance_to_highest_km"] = course["cumulative"][course["highest_index"]]

    # 출발점, 최고점, 경로 끝의 높이로 최고점 뒤에 산 아래로 내려가는지 정한다.
    ends = [course["points"][i] for course in courses for i in (0, course["highest_index"], -1)]
    elevations = fetch_elevations(ends, cache_path)
    for course in courses:
        points = course["points"]
        start, highest, end = (elevations[point_key(*points[i])] for i in (0, course["highest_index"], -1))
        course["end_heights"] = (start, highest, end)
        course["descends_along_route"] = end < (start + highest) / 2

    # 내려가는 코스는 최고점 뒤 길에서 다시 오르는 높이를 센다.
    samples = {}
    for course in courses:
        if course["descends_along_route"]:
            samples[course["name"], course["code"]] = [
                course["points"][i] for i in sample_indices(course["cumulative"], course["highest_index"])
            ]
    elevations = fetch_elevations([point for points in samples.values() for point in points], cache_path)
    for course in courses:
        course["descent_climb_m"] = 0
        points = samples.get((course["name"], course["code"]))
        if points:
            heights = [elevations[point_key(*point)] for point in points if elevations[point_key(*point)] is not None]
            course["descent_climb_m"] = round(climb_m(heights))

    lines = [
        "-- Generated by tools/build_course_highest_points.py",
        "-- 코스마다 가장 높은 지점. 경로가 정상 좌표에서 "
        f"{int(SUMMIT_RADIUS_KM * 1000)}m 안을 지나면 정상, 아니면 경로에서 가장 높은 점이다.",
        "-- 정상이 아닌 최고점의 높이는 OpenTopoData SRTM 30m 지형 자료 값이다.",
        "",
    ]
    for course in courses:
        where = f"WHERE m.code = {course['code']} AND c.name = {sql_quote(course['name'])};"
        if course["passes_summit"]:
            lat, lon = course["summit"]
            altitude_sql = "m.altitude"
            note = f"정상을 지남 (정상까지 가장 가까울 때 {course['summit_distance_km'] * 1000:.0f}m)"
        else:
            measured = [point for point in course["points"] if elevations[point_key(*point)] is not None]
            lat, lon = max(measured, key=lambda point: elevations[point_key(*point)])
            altitude_sql = str(round(elevations[point_key(lat, lon)]))
            note = f"정상을 지나지 않음 (정상까지 가장 가까울 때 {course['summit_distance_km']:.1f}km)"
        total_km = course["cumulative"][-1]
        if course["descends_along_route"]:
            route_note = (
                f"최고점까지 {course['distance_to_highest_km']:.1f}km, 그 뒤 {total_km - course['distance_to_highest_km']:.1f}km를 "
                f"내려감(다시 오르는 높이 {course['descent_climb_m']}m)"
            )
        else:
            route_note = f"경로 {total_km:.1f}km를 올라 같은 길로 내려옴"
        lines += [
            f"-- {course['name']}: {note}",
            f"--   {route_note}",
            f"SET @highest_grid_id = ensure_grid_id({lon}, {lat});",
            "UPDATE course c JOIN mountain m ON m.id = c.mountain_id",
            f"SET c.passes_summit = {'TRUE' if course['passes_summit'] else 'FALSE'},",
            f"    c.highest_latitude = {lat},",
            f"    c.highest_longitude = {lon},",
            "    c.highest_grid_id = @highest_grid_id,",
            f"    c.altitude = {altitude_sql},",
            f"    c.distance_to_highest_km = {course['distance_to_highest_km']:.2f},",
            f"    c.descends_along_route = {'TRUE' if course['descends_along_route'] else 'FALSE'},",
            f"    c.descent_climb_m = {course['descent_climb_m']}",
            where,
            "",
        ]

    output = initdb / "04_course_highest_points.sql"
    output.write_text("\n".join(lines), encoding="utf-8")
    passing = sum(course["passes_summit"] for course in courses)
    print(f"Wrote {output}: {len(courses)} courses, {passing} pass the summit, {len(courses) - passing} do not")
    for course in courses:
        if course["descends_along_route"]:
            start, highest, end = course["end_heights"]
            print(
                f"  descends: {course['name']} highest {course['distance_to_highest_km']:.1f}/{course['cumulative'][-1]:.1f}km "
                f"heights {start:.0f}/{highest:.0f}/{end:.0f}m climb {course['descent_climb_m']}m"
            )


def main():
    parser = argparse.ArgumentParser()
    repo_default = Path(__file__).resolve().parents[1]
    parser.add_argument("--repo", default=str(repo_default))
    parser.add_argument("--cache", default=str(repo_default / "tools" / ".cache" / "elevations-srtm30m.json"))
    args = parser.parse_args()
    build(Path(args.repo), Path(args.cache))


if __name__ == "__main__":
    main()
