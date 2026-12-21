#!/usr/bin/env python3
"""코스마다 어느 기상특보 구역에 걸리는지 정해 initdb/05_course_warning_regions.sql로 만든다.

- 코스의 모든 경로 점이 어느 읍면동에 있는지 찾고, 읍면동을 특보구역으로 바꾼다.
  산지·평지처럼 한 시군 안에서 나뉜 구역의 기준은 기상청 특보구역 안내를 따른다.
  https://www.weather.go.kr/w/forecast/guide/wrn-area.do
- 제주도와 구례군은 읍면동이 아니라 높이로 나뉘므로 경로 점의 높이(SRTM 30m)를 쓴다.
- 경로가 지나지 않아도 NEARBY_M 안에 있는 구역은 함께 연결한다.
  높이로 나뉜 구역 사이의 거리는 재지 않는다.

입력
- initdb/03_courses_and_points.sql
- --boundary: 읍면동 경계 GeoJSON. https://github.com/vuski/admdongkor 의 ver20261001을 썼다.
  이용 조건이 분명하지 않아 저장소에는 넣지 않고, 계산 결과만 넣는다.
- --regions: 특보구역 목록 JSON. 기상청 API허브
  /api/typ01/url/wrn_reg.php?tmfc=0&disp=3&help=0 의 응답을 그대로 저장한 파일이다.

구역이 바뀌면(특보구역 번호는 1년에 몇 번 바뀐다) 목록을 다시 받아 이 도구를 실행한다.
"""
import argparse
import json
import math
from datetime import datetime
from pathlib import Path

from build_course_highest_points import fetch_elevations, parse_courses, point_key
from build_local_init_data import sql_quote

NEARBY_M = 100.0
# 경계를 이만큼 넓혀 가까운 읍면동만 거리를 잰다.
SEARCH_DEGREES = 0.003
METERS_PER_DEGREE_LAT = 110_950.0
METERS_PER_DEGREE_LON = 111_320.0

JEJU_CODE = 118
JEJU_MOUNTAIN_M = 600
JEJU_MIDDLE_M = 200
GURYE_MOUNTAIN_M = 300
GURYE_MOUNTAIN_TOWNS = {"토지면", "마산면", "광의면", "산동면"}

# 산지에 들어가는 읍면동. 같은 시군의 나머지는 평지다.
MOUNTAIN_TOWNS = {
    "속초시": ("속초", {"대포동", "노학동", "도문동", "설악동"}),
    "고성군": ("고성", {"간성읍", "수동면"}),
    "양양군": ("양양", {"강현면", "서면", "현북면"}),
    "인제군": ("인제", {"서화면", "북면", "기린면", "상남면"}),
    "평창군": ("평창", {"진부면", "대관령면"}),
    "강릉시": ("강릉", {"연곡면", "성산면", "왕산면"}),
    "홍천군": ("홍천", {"내면"}),
}
# 군이 방향으로 나뉜 곳은 코스가 지나는 읍면만 적는다. 없는 읍면이 나오면 멈춘다.
DIVIDED_TOWNS = {
    "산청군": {"삼장면": "산청서남부", "시천면": "산청서남부"},
    "함양군": {"마천면": "함양중부"},
    "하동군": {"화개면": "하동북부", "청암면": "하동북부", "악양면": "하동북부"},
    "합천군": {"가야면": "합천서북부"},
}
SEOUL_REGIONS = {"은평구": "서울서북권", "종로구": "서울서북권", "강북구": "서울동북권", "도봉구": "서울동북권",
                 "성북구": "서울동북권"}
GWANGJU_EAST = {"동구", "서구", "남구", "북구"}
# 구역 목록에는 도가 다른 고성이 둘 있다. 코스가 있는 곳은 강원도뿐이라 산지·평지로만 쓰인다.


class Town:
    def __init__(self, feature):
        geometry = feature["geometry"]
        polygons = geometry["coordinates"]
        if geometry["type"] == "Polygon":
            polygons = [polygons]
        self.name = feature["properties"]["adm_nm"]
        self.rings = [[(point[0], point[1]) for point in ring] for polygon in polygons for ring in polygon]
        longitudes = [x for ring in self.rings for x, _ in ring]
        latitudes = [y for ring in self.rings for _, y in ring]
        self.box = (min(longitudes), min(latitudes), max(longitudes), max(latitudes))

    def in_box(self, latitude, longitude, margin=0.0):
        west, south, east, north = self.box
        return west - margin <= longitude <= east + margin and south - margin <= latitude <= north + margin

    def contains(self, latitude, longitude):
        if not self.in_box(latitude, longitude):
            return False
        inside = False
        for ring in self.rings:
            for (x1, y1), (x2, y2) in zip(ring, ring[1:]):
                if (y1 > latitude) != (y2 > latitude) and longitude < (x2 - x1) * (latitude - y1) / (y2 - y1) + x1:
                    inside = not inside
        return inside

    def distance_m(self, points):
        """경로 점들에서 이 읍면동 경계까지 가장 가까운 거리(m)."""
        south = min(lat for lat, _ in points) - SEARCH_DEGREES
        north = max(lat for lat, _ in points) + SEARCH_DEGREES
        west = min(lon for _, lon in points) - SEARCH_DEGREES
        east = max(lon for _, lon in points) + SEARCH_DEGREES
        kx = METERS_PER_DEGREE_LON * math.cos(math.radians((south + north) / 2))
        ky = METERS_PER_DEGREE_LAT
        best = math.inf
        for ring in self.rings:
            for (x1, y1), (x2, y2) in zip(ring, ring[1:]):
                if max(x1, x2) < west or min(x1, x2) > east or max(y1, y2) < south or min(y1, y2) > north:
                    continue
                dx, dy = (x2 - x1) * kx, (y2 - y1) * ky
                length = dx * dx + dy * dy
                for latitude, longitude in points:
                    px, py = (longitude - x1) * kx, (latitude - y1) * ky
                    t = min(1.0, max(0.0, (px * dx + py * dy) / length)) if length else 0.0
                    best = min(best, math.hypot(px - t * dx, py - t * dy))
        return best


def region_name(town_name, elevation):
    """읍면동 이름(과 높이)을 특보구역 이름으로 바꾼다."""
    parts = town_name.split()
    province, city, town = parts[0], parts[1], parts[-1]
    if province.startswith("서울"):
        return SEOUL_REGIONS[city]
    if province.startswith("제주"):
        if elevation >= JEJU_MOUNTAIN_M:
            return "제주도산지"
        if elevation >= JEJU_MIDDLE_M:
            return f"{city}중산간"
        raise ValueError(f"제주 해안 쪽 구역은 아직 정하지 않았다: {town_name} {elevation}m")
    if city == "구례군":
        high = town in GURYE_MOUNTAIN_TOWNS and elevation >= GURYE_MOUNTAIN_M
        return "구례산간" if high else "구례평지"
    if city in MOUNTAIN_TOWNS:
        prefix, mountain_towns = MOUNTAIN_TOWNS[city]
        return prefix + ("산지" if town in mountain_towns else "평지")
    if city in DIVIDED_TOWNS:
        return DIVIDED_TOWNS[city][town]
    if city in GWANGJU_EAST and ("광주" in province):
        return "광주동부"
    if city.startswith("고양시"):
        return "고양"
    return city[:-1]


def read_region_ids(path: Path, now: str):
    """지금 유효한 육상 구역의 {이름: 번호}. 이름이 겹치면 None을 넣어 쓰지 못하게 한다."""
    ids = {}
    for row in json.loads(path.read_text(encoding="utf-8")):
        if not row["REG_ID"].startswith("L") or not row["TM_ST"] <= now < row["TM_ED"]:
            continue
        name = row["REG_KO"].strip()
        ids[name] = None if name in ids else row["REG_ID"]
    return ids


def is_split_by_height(town_name):
    return town_name.startswith("제주") or " 구례군 " in f" {town_name} "


def course_regions(course, towns, elevations):
    """(지나는 구역 이름들, {가까운 구역 이름: 거리})."""
    near_towns = [town for town in towns
                  if any(town.in_box(lat, lon, SEARCH_DEGREES) for lat, lon in course["points"])]
    passed = []
    touched = set()
    for latitude, longitude in course["points"]:
        town = next((t for t in near_towns if t.contains(latitude, longitude)), None)
        if town is None:
            raise ValueError(f"읍면동을 찾지 못한 경로 점: {course['name']} {latitude},{longitude}")
        touched.add(town.name)
        elevation = elevations.get(point_key(latitude, longitude))
        if is_split_by_height(town.name) and elevation is None:
            continue
        name = region_name(town.name, elevation)
        if name not in passed:
            passed.append(name)

    nearby = {}
    for town in near_towns:
        if town.name in touched or is_split_by_height(town.name) and town.name.startswith("제주"):
            continue
        distance = town.distance_m(course["points"])
        if distance > NEARBY_M:
            continue
        name = region_name(town.name, GURYE_MOUNTAIN_M)
        if name not in passed:
            nearby[name] = min(distance, nearby.get(name, math.inf))
    return passed, nearby


def build(repo: Path, boundary: Path, regions: Path, cache: Path, now: str):
    initdb = repo / "initdb"
    courses = parse_courses(initdb / "03_courses_and_points.sql")
    towns = [Town(feature) for feature in json.loads(boundary.read_text(encoding="utf-8"))["features"]]
    region_ids = read_region_ids(regions, now)
    # 높이로 나뉘는 곳은 제주도와 지리산(구례)뿐이다.
    elevations = fetch_elevations(
        [point for course in courses for point in course["points"]
         if course["code"] == JEJU_CODE or any(t.in_box(*point) for t in towns if " 구례군 " in t.name)],
        cache,
    )

    sql = [
        "-- Generated by tools/build_course_warning_regions.py",
        "-- 코스마다 걸리는 기상특보 구역. 경로가 지나는 구역과, 지나지 않아도 100m 안에 있는 구역이다.",
        f"-- 구역 번호는 {now[:4]}-{now[4:6]}-{now[6:8]}에 유효한 기상청 특보구역 목록을 따른다.",
        "",
        "DELETE FROM course_warning_region;",
        "",
    ]
    rows = 0
    nearby_rows = 0
    used = set()
    for course in courses:
        passed, nearby = course_regions(course, towns, elevations)
        names = passed + sorted(nearby, key=nearby.get)
        ids = []
        for name in names:
            region_id = region_ids.get(name)
            if region_id is None:
                raise ValueError(f"특보구역 번호를 하나로 정할 수 없음: {name}")
            ids.append(region_id)
        sql.append(f"-- {course['name']}: {', '.join(passed)}")
        for name in sorted(nearby, key=nearby.get):
            sql.append(f"--   지나지 않지만 가까움: {name} {nearby[name]:.0f}m")
        sql.append("INSERT INTO course_warning_region (course_id, region_id)")
        sql.append("SELECT c.id, r.region_id")
        sql.append("FROM course c JOIN mountain m ON m.id = c.mountain_id")
        sql.append("JOIN (" + " UNION ALL ".join(
            f"SELECT '{region_id}'" + (" AS region_id" if index == 0 else "") for index, region_id in enumerate(ids)
        ) + ") r")
        sql.append(f"WHERE m.code = {course['code']} AND c.name = {sql_quote(course['name'])};")
        sql.append("")
        rows += len(ids)
        nearby_rows += len(nearby)
        used.update(ids)

    output = initdb / "05_course_warning_regions.sql"
    output.write_text("\n".join(sql), encoding="utf-8", newline="\n")
    print(f"Wrote {output}: {len(courses)} courses, {rows} links ({nearby_rows} nearby), {len(used)} regions")


def main():
    repo_default = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", default=str(repo_default))
    parser.add_argument("--boundary", required=True)
    parser.add_argument("--regions", required=True)
    parser.add_argument("--cache", default=str(repo_default / "tools" / ".cache" / "elevations-srtm30m.json"))
    parser.add_argument("--now", default=datetime.now().strftime("%Y%m%d%H%M"),
                        help="이 시각(년월일시분)에 유효한 구역 번호를 쓴다")
    args = parser.parse_args()
    build(Path(args.repo), Path(args.boundary), Path(args.regions), Path(args.cache), args.now)


if __name__ == "__main__":
    main()
