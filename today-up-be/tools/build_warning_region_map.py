#!/usr/bin/env python3
"""특보 화면에 쓰는 특보구역 자료를 만든다. 결과는 today-up-fe/src/assets에 둔다.

- warning-regions.json: 지도에 그릴 구역 경계
- warning-cities.json: 여러 구역으로 나뉜 시군. 모두 같은 특보일 때 시군 이름 하나로 적는 데 쓴다.

경계를 만드는 방법

1. 읍면동 경계에서, 같은 특보구역끼리 맞닿은 선을 지우고 나머지를 구역의 경계로 쓴다.
2. 제주도와 구례군은 높이로 나뉜다. 지형 높이를 격자로 받아 등고선을 긋고, 읍면동 경계와 만나는 곳에서 잘라 쓴다.
3. 선을 TOLERANCE_DEG 안에서 단순하게 한다. 이웃한 두 구역이 같은 선을 쓰므로 사이가 벌어지지 않는다.

입력
- --boundary: 읍면동 경계 GeoJSON. https://github.com/vuski/admdongkor 의 ver20261001을 썼다.
  CC BY 4.0이고 원자료는 통계청 SGIS(공공누리 제1유형)다. 지도를 보여 주는 화면에 출처를 적는다.
- --regions: 특보구역 목록 JSON. 기상청 API허브
  /api/typ01/url/wrn_reg.php?tmfc=0&disp=3&help=0 의 응답을 그대로 저장한 파일이다.

구역 하나라도 경계를 만들지 못하면 멈춘다.
"""
import argparse
import json
import math
from collections import defaultdict
from datetime import datetime
from pathlib import Path

from build_course_highest_points import fetch_elevations, point_key
from warning_regions import GURYE_MOUNTAIN_M, ISLANDS, JEJU_MIDDLE_M, JEJU_MOUNTAIN_M, is_split_by_height, \
    read_full_names, read_region_ids, region_name, split_cities

TOLERANCE_DEG = 0.0015
# 이보다 작은 섬은 뺀다(약 0.2㎢). 구역에서 가장 큰 땅과 KEEP_BOXES 안의 섬은 남긴다.
MIN_ISLAND_DEG2 = 2e-5
KEEP_BOXES = [(131.8, 37.2, 131.9, 37.3)]  # 독도
# 작은 오름처럼 등고선이 좁게 닫힌 곳은 뺀다(약 3㎢).
MIN_CONTOUR_DEG2 = 3e-4

# 높이로 나뉘는 곳: (경도·위도 범위, 나누는 높이들)
HEIGHT_AREAS = [
    ((126.14, 33.10, 126.98, 33.58), (JEJU_MIDDLE_M, JEJU_MOUNTAIN_M)),
    ((127.36, 35.13, 127.68, 35.38), (GURYE_MOUNTAIN_M,)),
]
HEIGHT_GRID_DEG = 0.005

# 화면 좌표: x = (경도 - WEST) * X_SCALE, y = (NORTH - 위도) * Y_SCALE. 한 칸이 약 55m다.
WEST = 124.5
NORTH = 38.7
Y_SCALE = 2000
X_SCALE = round(Y_SCALE * math.cos(math.radians(36.3)), 2)

# 이름 적을 자리는 구역의 범위를 가로세로 이만큼 나눈 점 가운데서 고른다.
LABEL_GRID = 24

MICRO = 1_000_000  # 좌표는 백만분의 1도 단위 정수로 다뤄 같은 점을 정확히 맞춘다.


def edge_of(a, b):
    return (a, b) if a < b else (b, a)


def signed_area(ring):
    return sum(x1 * y2 - x2 * y1 for (x1, y1), (x2, y2) in zip(ring, ring[1:])) / 2


def box_of(points):
    xs, ys = [x for x, _ in points], [y for _, y in points]
    return min(xs), min(ys), max(xs), max(ys)


def inside(ring, box, x, y):
    if not (box[0] <= x <= box[2] and box[1] <= y <= box[3]):
        return False
    result = False
    for (x1, y1), (x2, y2) in zip(ring, ring[1:]):
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            result = not result
    return result


class Land:
    """읍면동 하나, 또는 읍면동에서 따로 떼어 낸 섬."""

    def __init__(self, town_name, polygons, region=None):
        self.town_name = town_name
        self.province = town_name.split()[0]
        self.rings = [ring for polygon in polygons for ring in polygon]
        self.boxes = [box_of(ring) for ring in self.rings]
        self.region = region
        self.by_height = region is None and is_split_by_height(town_name)

    def region_at(self, elevation):
        return self.region or region_name(self.town_name, elevation)

    def contains(self, x, y):
        return sum(inside(ring, box, x, y) for ring, box in zip(self.rings, self.boxes)) % 2 == 1


def read_lands(path: Path):
    lands = []
    for feature in json.loads(path.read_text(encoding="utf-8"))["features"]:
        name = feature["properties"]["adm_nm"]
        geometry = feature["geometry"]
        polygons = geometry["coordinates"] if geometry["type"] == "MultiPolygon" else [geometry["coordinates"]]
        polygons = [[[(round(p[0] * MICRO), round(p[1] * MICRO)) for p in ring] for ring in polygon]
                    for polygon in polygons]
        for region, (west, south, east, north) in ISLANDS.get(name, []):
            def is_island(polygon):
                x1, y1, x2, y2 = box_of(polygon[0])
                return west * MICRO <= x1 and south * MICRO <= y1 and x2 <= east * MICRO and y2 <= north * MICRO

            islands = [polygon for polygon in polygons if is_island(polygon)]
            polygons = [polygon for polygon in polygons if not is_island(polygon)]
            if not islands:
                raise ValueError(f"섬을 찾지 못했다: {region}")
            lands.append(Land(name, islands, region))
        lands.append(Land(name, polygons))
    return lands


def contour_rings(area, level, cache):
    """높이 level의 등고선. 격자 칸마다 선이 지나는 두 변을 잇는다."""
    (west, south, east, north), _ = area
    columns = round((east - west) / HEIGHT_GRID_DEG) + 1
    rows = round((north - south) / HEIGHT_GRID_DEG) + 1
    lon = [west + HEIGHT_GRID_DEG * i for i in range(columns)]
    lat = [south + HEIGHT_GRID_DEG * j for j in range(rows)]
    # 바다는 높이가 없다. 등고선이 격자점을 정확히 지나지 않게 조금 올려 둔다.
    height = [[(cache.get(point_key(y, x)) or 0) + 0.01 for x in lon] for y in lat]
    # 범위 밖으로 이어지는 산에서도 선이 닫히게 가장자리를 낮춘다. 범위는 나눌 읍면보다 넓게 잡았다.
    for j in range(rows):
        for i in range(columns):
            if i in (0, columns - 1) or j in (0, rows - 1):
                height[j][i] = 0.01

    def crossing(p, q):
        (i1, j1), (i2, j2) = sorted((p, q))
        t = (level - height[j1][i1]) / (height[j2][i2] - height[j1][i1])
        return (round((lon[i1] + (lon[i2] - lon[i1]) * t) * MICRO), round((lat[j1] + (lat[j2] - lat[j1]) * t) * MICRO))

    links = defaultdict(list)
    for j in range(rows - 1):
        for i in range(columns - 1):
            corners = [(i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)]
            high = [height[y][x] >= level for x, y in corners]
            cut = [k for k in range(4) if high[k] != high[(k + 1) % 4]]
            pairs = [cut] if len(cut) == 2 else []
            if len(cut) == 4:
                middle_high = sum(height[y][x] for x, y in corners) / 4 >= level
                # 가운데가 높으면 낮은 모서리를, 낮으면 높은 모서리를 하나씩 떼어 낸다.
                pairs = [((k - 1) % 4, k) for k in range(4) if high[k] != middle_high]
            for a, b in pairs:
                p = crossing(corners[a], corners[(a + 1) % 4])
                q = crossing(corners[b], corners[(b + 1) % 4])
                if p != q:
                    links[p].append(q)
                    links[q].append(p)

    rings = []
    seen = set()
    for start in links:
        if start in seen:
            continue
        ring = [start]
        seen.add(start)
        while following := next((p for p in links[ring[-1]] if p not in seen), None):
            seen.add(following)
            ring.append(following)
        ring.append(start)
        if abs(signed_area(ring)) / MICRO ** 2 >= MIN_CONTOUR_DEG2:
            rings.append(ring)
    return rings


class Contours:
    def __init__(self, cache):
        # (낮은 쪽 높이, 이 등고선의 높이, 선, 범위)
        self.rings = []
        for area in HEIGHT_AREAS:
            for below, level in zip((0, *area[1]), area[1]):
                self.rings += [(below, level, ring, box_of(ring)) for ring in contour_rings(area, level, cache)]

    def elevation_at(self, x, y):
        """점이 들어가는 가장 높은 등고선의 높이. 선 안의 구멍은 한 단계 낮다."""
        counts = defaultdict(int)
        for _, level, ring, box in self.rings:
            counts[level] += inside(ring, box, x, y)
        return max((level for level, count in counts.items() if count % 2 == 1), default=0)


def split_at_crossings(first, second):
    """두 선분 모음이 만나는 점에서 양쪽을 모두 자른다. {선분: 자른 선분들}"""
    size = MICRO // 100
    cells = defaultdict(list)

    def cells_of(edge):
        (x1, y1), (x2, y2) = edge
        for cx in range(min(x1, x2) // size, max(x1, x2) // size + 1):
            for cy in range(min(y1, y2) // size, max(y1, y2) // size + 1):
                yield cx, cy

    for edge in second:
        for cell in cells_of(edge):
            cells[cell].append(edge)
    cuts = defaultdict(set)
    for edge in first:
        (x1, y1), (x2, y2) = edge
        for other in {other for cell in cells_of(edge) for other in cells.get(cell, ())}:
            (x3, y3), (x4, y4) = other
            cross = (x2 - x1) * (y4 - y3) - (y2 - y1) * (x4 - x3)
            if cross == 0:
                continue
            t = ((x3 - x1) * (y4 - y3) - (y3 - y1) * (x4 - x3)) / cross
            u = ((x3 - x1) * (y2 - y1) - (y3 - y1) * (x2 - x1)) / cross
            if 0 <= t <= 1 and 0 <= u <= 1:
                point = (round(x1 + (x2 - x1) * t), round(y1 + (y2 - y1) * t))
                cuts[edge].add(point)
                cuts[other].add(point)

    def pieces(edge):
        a, b = edge
        points = sorted({a, b} | cuts[edge], key=lambda p: (p[0] - a[0]) ** 2 + (p[1] - a[1]) ** 2)
        return list(zip(points, points[1:]))

    return {edge: pieces(edge) for edge in (*first, *second)}


def region_edges(lands, contours):
    """{선분: (양쪽 구역들, 시도 경계인지)}. 양쪽이 같은 구역인 선분은 없다."""
    owners = defaultdict(list)
    for land in lands:
        for ring in land.rings:
            for a, b in zip(ring, ring[1:]):
                if a != b:
                    owners[edge_of(a, b)].append(land)

    result = {}

    def add(edge, regions, provinces=()):
        regions = tuple(sorted(set(regions)))
        if len(regions) == 2 or len(regions) == 1 and len(provinces) == 1:
            result[edge_of(*edge)] = (regions, len(set(provinces)) == 2)

    height_edges = []
    for edge, sides in owners.items():
        if any(land.by_height for land in sides):
            height_edges.append(edge)
        else:
            add(edge, [land.region_at(None) for land in sides], [land.province for land in sides])

    contour_levels = {edge_of(a, b): (below, level) for below, level, ring, _ in contours.rings
                      for a, b in zip(ring, ring[1:])}
    pieces = split_at_crossings(height_edges, list(contour_levels))
    for edge in height_edges:
        for (x1, y1), (x2, y2) in pieces[edge]:
            elevation = contours.elevation_at((x1 + x2) / 2, (y1 + y2) / 2)
            add(((x1, y1), (x2, y2)), [land.region_at(elevation) for land in owners[edge]],
                [land.province for land in owners[edge]])
    height_lands = [land for land in lands if land.by_height]
    for edge, levels in contour_levels.items():
        for (x1, y1), (x2, y2) in pieces[edge]:
            land = next((land for land in height_lands if land.contains((x1 + x2) / 2, (y1 + y2) / 2)), None)
            if land:
                add(((x1, y1), (x2, y2)), [land.region_at(level) for level in levels])
    return result


def join_edges(edges):
    """갈림길 사이의 선분들을 한 줄로 잇는다. [(구역들, 시도 경계인지, 점들)]"""
    neighbors = defaultdict(list)
    for a, b in edges:
        neighbors[a].append(b)
        neighbors[b].append(a)

    def is_junction(point):
        near = neighbors[point]
        return len(near) != 2 or edges[edge_of(point, near[0])] != edges[edge_of(point, near[1])]

    used = set()
    lines = []

    def follow(a, b):
        line = [a, b]
        used.add(edge_of(a, b))
        while line[-1] != line[0] and not is_junction(line[-1]):
            following = next(p for p in neighbors[line[-1]] if p != line[-2])
            used.add(edge_of(line[-1], following))
            line.append(following)
        lines.append((*edges[edge_of(a, b)], line))

    for start_at_junction in (True, False):
        for a, b in edges:
            for start, end in ((a, b), (b, a)):
                if edge_of(a, b) not in used and (is_junction(start) or not start_at_junction):
                    follow(start, end)
    return lines


def simplify(points):
    """선에서 TOLERANCE_DEG보다 덜 벗어나는 점을 뺀다(Douglas-Peucker)."""
    ratio = X_SCALE / Y_SCALE
    flat = [(x * ratio, y) for x, y in points]
    keep = {0, len(points) - 1}
    ranges = [(0, len(points) - 1)]
    while ranges:
        start, end = ranges.pop()
        (x1, y1), (x2, y2) = flat[start], flat[end]
        dx, dy = x2 - x1, y2 - y1
        length = dx * dx + dy * dy
        farthest, index = 0, None
        for i in range(start + 1, end):
            x, y = flat[i]
            t = min(1, max(0, ((x - x1) * dx + (y - y1) * dy) / length)) if length else 0
            distance = (x - x1 - t * dx) ** 2 + (y - y1 - t * dy) ** 2
            if distance > farthest:
                farthest, index = distance, i
        if farthest > (TOLERANCE_DEG * MICRO) ** 2:
            keep.add(index)
            ranges += [(start, index), (index, end)]
    return [points[i] for i in sorted(keep)]


def close_rings(name, lines):
    """구역을 둘러싼 선들을 이어 닫힌 고리로 만든다."""
    by_end = defaultdict(list)
    for index, line in enumerate(lines):
        by_end[line[0]].append(index)
        by_end[line[-1]].append(index)
    left = set(range(len(lines)))
    rings = []
    while left:
        ring = list(lines[left.pop()])
        while ring[0] != ring[-1]:
            index = next((i for i in by_end[ring[-1]] if i in left), None)
            if index is None:
                raise ValueError(f"경계가 닫히지 않는다: {name}")
            left.discard(index)
            line = lines[index]
            ring += line[1:] if line[0] == ring[-1] else line[-2::-1]
        rings.append(ring)
    return rings


def to_screen(point):
    return round((point[0] / MICRO - WEST) * X_SCALE), round((NORTH - point[1] / MICRO) * Y_SCALE)


def svg_path(points, closed):
    """첫 점만 절대 좌표로, 나머지는 앞 점과의 차이로 적는다."""
    screen = [to_screen(point) for point in points]
    steps = [(x2 - x1, y2 - y1) for (x1, y1), (x2, y2) in zip(screen, screen[1:]) if (x1, y1) != (x2, y2)]
    if closed and steps:
        steps.pop()
    text = "l" + " ".join(f"{dx} {dy}" for dx, dy in steps).replace(" -", "-") if steps else "h0"
    return f"M{screen[0][0]} {screen[0][1]}{text}" + ("z" if closed else "")


def is_kept(ring):
    x1, y1, x2, y2 = (value / MICRO for value in box_of(ring))
    return abs(signed_area(ring)) / MICRO ** 2 >= MIN_ISLAND_DEG2 \
        or any(west <= x1 and south <= y1 and x2 <= east and y2 <= north for west, south, east, north in KEEP_BOXES)


def label_point(rings):
    """이름을 적을 자리. 가장 큰 땅 안에서 경계와 가장 먼 점이다.

    초승달이나 고리 모양 구역은 범위의 한가운데가 구역 밖일 수 있어 직접 찾는다.
    글자는 옆으로 길어서 가로 거리를 절반으로 친다.
    """
    outer = [to_screen(point) for point in rings[0]]
    screen = [[to_screen(point) for point in ring] for ring in rings]
    boxes = [box_of(ring) for ring in screen]
    edges = [((x1 / 2, y1), (x2 / 2, y2)) for ring in screen for (x1, y1), (x2, y2) in zip(ring, ring[1:])]
    left, top, right, bottom = box_of(outer)
    best, farthest = ((left + right) / 2, (top + bottom) / 2), 0
    for i in range(1, LABEL_GRID):
        for j in range(1, LABEL_GRID):
            x, y = left + (right - left) * i / LABEL_GRID, top + (bottom - top) * j / LABEL_GRID
            # 구멍 안이면 고리 두 개에 들어 짝수가 된다.
            if sum(inside(ring, box, x, y) for ring, box in zip(screen, boxes)) % 2 == 0:
                continue
            nearest = math.inf
            for (x1, y1), (x2, y2) in edges:
                dx, dy = x2 - x1, y2 - y1
                length = dx * dx + dy * dy
                t = min(1, max(0, ((x / 2 - x1) * dx + (y - y1) * dy) / length)) if length else 0
                nearest = min(nearest, (x / 2 - x1 - t * dx) ** 2 + (y - y1 - t * dy) ** 2)
                if nearest <= farthest:
                    break
            if nearest > farthest:
                best, farthest = (x, y), nearest
    return round(best[0]), round(best[1])


def height_points():
    return [(south + HEIGHT_GRID_DEG * j, west + HEIGHT_GRID_DEG * i)
            for (west, south, east, north), _ in HEIGHT_AREAS
            for j in range(round((north - south) / HEIGHT_GRID_DEG) + 1)
            for i in range(round((east - west) / HEIGHT_GRID_DEG) + 1)]


def write_json(path: Path, data):
    text = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    path.write_text(text + "\n", encoding="utf-8", newline="\n")
    print(f"Wrote {path}: {len(text) / 1024:.1f}KB")


def build(boundary: Path, regions: Path, cache: Path, output: Path, cities_output: Path, now: str):
    region_ids = read_region_ids(regions, now)
    lands = read_lands(boundary)
    contours = Contours(fetch_elevations(height_points(), cache))
    lines = [(names, is_province, simplify(points))
             for names, is_province, points in join_edges(region_edges(lands, contours))]

    lines_by_region = defaultdict(list)
    for names, _, points in lines:
        for name in names:
            lines_by_region[name].append(points)
    if lines_by_region.keys() != region_ids.keys():
        raise ValueError(f"구역 목록과 경계가 맞지 않는다: {sorted(lines_by_region.keys() ^ region_ids.keys())}")

    result = {}
    for name, region_id in sorted(region_ids.items(), key=lambda item: item[1]):
        rings = sorted(close_rings(name, lines_by_region[name]), key=lambda ring: -abs(signed_area(ring)))
        kept = rings[:1] + [ring for ring in rings[1:] if is_kept(ring)]
        result[region_id] = {
            "path": "".join(svg_path(ring, True) for ring in kept),
            "box": box_of([to_screen(point) for ring in kept for point in ring]),
            # 가장 큰 땅의 범위와, 그 안에서 이름을 적을 자리.
            "mainBox": box_of([to_screen(point) for point in rings[0]]),
            "label": label_point(kept),
        }

    data = {
        "validAt": f"{now[:4]}-{now[4:6]}-{now[6:8]}",
        "projection": {"west": WEST, "north": NORTH, "xScale": X_SCALE, "yScale": Y_SCALE},
        "provinceLines": "".join(svg_path(points, False) for _, is_province, points in lines if is_province),
        "regions": result,
    }
    write_json(output, data)
    write_json(cities_output, split_cities(region_ids, read_full_names(regions)))


def main():
    repo = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser()
    parser.add_argument("--boundary", required=True, type=Path)
    parser.add_argument("--regions", required=True, type=Path)
    parser.add_argument("--cache", type=Path, default=Path(__file__).parent / ".cache" / "elevations-srtm30m.json")
    parser.add_argument("--output", type=Path, default=repo / "today-up-fe" / "src" / "assets" / "warning-regions.json")
    parser.add_argument("--cities-output", type=Path,
                        default=repo / "today-up-fe" / "src" / "assets" / "warning-cities.json")
    parser.add_argument("--now", default=datetime.now().strftime("%Y%m%d%H%M"),
                        help="이 시각(년월일시분)에 유효한 구역을 쓴다")
    args = parser.parse_args()
    build(args.boundary, args.regions, args.cache, args.output, args.cities_output, args.now)


if __name__ == "__main__":
    main()
