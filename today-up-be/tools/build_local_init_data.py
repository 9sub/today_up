#!/usr/bin/env python3
import argparse
import re
import shutil
import unicodedata
from pathlib import Path


MOUNTAIN_META = {
    "가야산": (1430, "해인사와 암릉 경관이 이어지는 국립공원 산입니다."),
    "계룡산": (845, "능선과 사찰 코스가 잘 알려진 충청권 대표 산입니다."),
    "내장산": (763, "단풍과 신선봉 탐방로로 알려진 국립공원 산입니다."),
    "덕유산": (1614, "향적봉과 구천동 계곡이 대표적인 국립공원 산입니다."),
    "무등산": (1187, "광주를 대표하는 산으로 주상절리와 능선 경관이 특징입니다."),
    "북한산": (836, "서울 도심과 가까운 암릉 중심의 국립공원 산입니다."),
    "설악산": (1708, "대청봉과 공룡능선으로 알려진 강원권 대표 산입니다."),
    "소백산": (1439, "비로봉과 완만한 능선길이 대표적인 국립공원 산입니다."),
    "속리산": (1058, "문장대와 법주사 일대 탐방로가 대표적인 산입니다."),
    "오대산": (1563, "비로봉과 선재길, 소금강 코스가 있는 국립공원 산입니다."),
    "월악산": (1097, "영봉과 충주호 조망이 특징인 국립공원 산입니다."),
    "월출산": (809, "기암과 능선 조망이 강한 남도 대표 산입니다."),
    "주왕산": (721, "협곡과 폭포 구간이 유명한 국립공원 산입니다."),
    "지리산": (1915, "천왕봉과 종주 코스로 알려진 국립공원 산입니다."),
    "치악산": (1288, "비로봉과 능선 산행 코스가 대표적인 국립공원 산입니다."),
    "태백산": (1567, "천제단과 완만한 능선 산행으로 알려진 산입니다."),
    "팔공산": (1193, "갓바위와 능선 코스가 대표적인 대구권 산입니다."),
    "한라산": (1950, "백록담과 다양한 고도별 탐방로가 있는 제주 대표 산입니다."),
}


def nfc(value: str) -> str:
    return unicodedata.normalize("NFC", value)


def sql_quote(value: str) -> str:
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'"


def compact(value: str) -> str:
    value = nfc(value)
    value = value.replace("_overview", "")
    value = value.replace("_", "")
    value = value.replace("-", "")
    value = value.replace(" ", "")
    return value


# 산마다 정상의 위도와 경도. 기상청 산악예보 응답에 적힌 값이며 일출·일몰 계산에 쓴다.
MOUNTAIN_LOCATION = {
    1: ("38.119169", "128.465222"),
    3: ("37.7941", "128.5431"),
    5: ("37.365167", "128.055611"),
    7: ("37.0964", "128.9161"),
    40: ("37.6587", "126.978"),
    53: ("36.3423", "127.2057"),
    57: ("36.543286", "127.870856"),
    59: ("36.886114", "128.105736"),
    62: ("34.7667", "126.7041"),
    65: ("35.124", "127.0089"),
    75: ("35.47832", "126.88919"),
    77: ("35.859067", "127.745839"),
    86: ("35.3371", "127.7306"),
    88: ("35.823125", "128.120825"),
    105: ("36.3895", "129.1627"),
    107: ("36.9574", "128.4844"),
    112: ("36.016389", "128.695"),
    118: ("33.360983", "126.535581"),
}


def parse_course_files(source: Path):
    course_files = sorted(source.glob("insert_*_courses_ensure_grid.sql"))
    mountains = {}
    courses = []
    for path in course_files:
        text = nfc(path.read_text())
        header = re.search(r"inserting\s+(.+?)(?:\s+\(code=(\d+)\))?\s+courses", text)
        if not header:
            continue
        mountain_name = header.group(1)
        code_match = re.search(r"WHERE\s+m\.code\s*=\s*(\d+)", text)
        code = int(header.group(2) or code_match.group(1))
        first_point = re.search(r"\((\d+\.\d+),\s*(\d+\.\d+),\s*@course_id,\s*ensure_grid_id", text)
        lon = first_point.group(1) if first_point else "127.0000000"
        lat = first_point.group(2) if first_point else "37.0000000"
        mountains[mountain_name] = {"code": code, "lon": lon, "lat": lat}

        for block in re.split(r"(?=-- Insert course:)", text):
            if "-- Insert course:" not in block:
                continue

            name_match = re.search(r"SELECT\s+'((?:[^']|'')+)'", block)
            image_id_match = re.search(r"m\.id,\s*(\d+)", block)
            if not name_match or not image_id_match:
                continue

            courses.append({
                "mountain": mountain_name,
                "name": name_match.group(1).replace("''", "'"),
                "image_id": int(image_id_match.group(1)),
            })
    return mountains, courses, course_files


def parse_mountain_meta(source: Path):
    path = source / "insert_mountain_meta.sql"
    if not path.exists():
        return {}

    text = nfc(path.read_text())
    pattern = re.compile(
        r"\((\d+),\s*'((?:[^']|'')+)'\s*,\s*(\d+),\s*'((?:[^']|'')*)'\s*,\s*(\d+),\s*(\d+)\)",
        flags=re.DOTALL,
    )
    result = {}
    for match in pattern.finditer(text):
        result[match.group(2).replace("''", "'")] = {
            "code": int(match.group(1)),
            "altitude": int(match.group(3)),
            "description": match.group(4).replace("''", "'"),
            "source_grid_id": int(match.group(5)),
            "image_id": int(match.group(6)),
        }
    return result


def collect_svgs(source: Path):
    root = source / "mountain_course"
    result = {}
    for path in root.rglob("*.svg"):
        rel = path.relative_to(root)
        if len(rel.parts) < 2:
            continue
        mountain = nfc(rel.parts[0])
        filename = nfc(rel.name)
        key = (mountain, compact(Path(filename).stem))
        result[key] = path
    return result


def find_svg(svg_map, mountain: str, course_name: str):
    wanted = compact(course_name)
    candidates = [(key, path) for key, path in svg_map.items() if key[0] == mountain]
    for key, path in candidates:
        if key[1] == wanted:
            return path
    for key, path in candidates:
        if wanted in key[1] or key[1] in wanted:
            return path
    return None


def write(path: Path, content: str):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content)


def collect_mountain_images(source: Path):
    root = source / "mountains"
    if not root.exists():
        return {}

    result = {}
    for path in root.iterdir():
        if path.is_file() and path.suffix.lower() in {".jpg", ".jpeg", ".png", ".webp"}:
            result[nfc(path.stem)] = path
    return result


def strip_function_definitions(text: str) -> str:
    """Drop ensure_grid_id definitions embedded in source course files.

    00_grid_function.sql is the only definition. A second copy in a course file
    replaces it for every statement that follows, so the two can drift apart.
    """
    return re.sub(
        r"^DELIMITER[ \t]+\$\$[ \t]*\r?\n.*?^DELIMITER[ \t]+;[ \t]*\r?\n?",
        "-- ensure_grid_id is defined in 00_grid_function.sql.\n",
        text,
        flags=re.S | re.M,
    )


def filter_missing_image_courses(text: str, skipped_image_ids: set[int]) -> str:
    if not skipped_image_ids:
        return text

    parts = re.split(r"(?=-- Insert course:)", text)
    kept = []
    for part in parts:
        image_id_match = re.search(r"m\.id,\s*(\d+)\s*\n", part)
        if image_id_match and int(image_id_match.group(1)) in skipped_image_ids:
            continue
        kept.append(part)
    return "".join(kept)


def update_existing_courses(text: str) -> str:
    """Add an UPDATE after each course lookup so existing rows are refreshed in place.

    The source files only insert a course when it is missing. Courses are not deleted
    before loading (other tables keep course ids), so without this UPDATE a changed
    value in the source would never reach a course that already exists.
    """
    pattern = re.compile(
        r"INSERT INTO course \((?P<columns>[^)]*)\)\s*"
        r"SELECT\s+(?P<name>'(?:[^']|'')*'),\s*(?P<values>[^\n]*)\n"
        r".*?SET @course_id = \(.*?\n\);\n",
        flags=re.S,
    )

    def add_update(match: re.Match) -> str:
        columns = [column.strip() for column in match.group("columns").split(",")]
        values = [value.strip() for value in match.group("values").split(",")]
        if columns[0] != "name" or len(columns) != len(values) + 1:
            raise ValueError(f"Cannot read course columns: {match.group('name')}")
        assignments = ",\n    ".join(
            f"c.{column} = {value}"
            for column, value in zip(columns[1:], values)
            if column != "mountain_id"
        )
        return (
            f"{match.group(0)}UPDATE course c JOIN mountain m ON m.id = c.mountain_id\n"
            f"SET {assignments}\nWHERE c.id = @course_id;\n"
        )

    updated, count = pattern.subn(add_update, text)
    if count != text.count("INSERT INTO course ("):
        raise ValueError("Some courses would not be updated.")
    return updated


def clean_generated_assets(directory: Path):
    if directory.exists():
        shutil.rmtree(directory)


def build(source: Path, repo: Path):
    source = source.expanduser().resolve()
    repo = repo.resolve()
    initdb = repo / "initdb"
    storage = repo / "storage"
    course_storage = storage / "course"
    mountain_storage = storage / "mountain"

    mountains, courses, course_files = parse_course_files(source)
    mountain_meta = parse_mountain_meta(source)
    svg_map = collect_svgs(source)
    mountain_image_map = collect_mountain_images(source)

    clean_generated_assets(course_storage)
    clean_generated_assets(mountain_storage)

    missing_mountain_images = []
    for mountain in sorted(mountains):
        image = mountain_image_map.get(mountain)
        if image is None:
            missing_mountain_images.append(mountain)
            continue
        target = mountain_storage / f"{mountain}{image.suffix.lower()}"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(image, target)

    course_image_rows = []
    missing_svgs = []
    skipped_image_ids = set()
    for course in sorted(courses, key=lambda item: item["image_id"]):
        svg = find_svg(svg_map, course["mountain"], course["name"])
        if svg is None:
            missing_svgs.append(f"{course['mountain']} / {course['name']} / image_id={course['image_id']}")
            skipped_image_ids.add(course["image_id"])
            continue
        target = course_storage / course["mountain"] / nfc(svg.name)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(svg, target)
        course_image_rows.append((course["image_id"], f"/storage/course/{course['mountain']}/{target.name}"))

    image_sql_rows = []
    mountain_image_ids = {}
    for mountain in sorted(mountains):
        image = mountain_image_map.get(mountain)
        if image is None:
            continue
        image_id = mountain_meta.get(mountain, {}).get("image_id", len(image_sql_rows) + 1)
        mountain_image_ids[mountain] = image_id
        image_sql_rows.append((image_id, f"/storage/mountain/{mountain}{image.suffix.lower()}"))

    write(initdb / "00_grid_function.sql", """DROP FUNCTION IF EXISTS ensure_grid_id;
DELIMITER //
CREATE FUNCTION ensure_grid_id(p_lon DOUBLE, p_lat DOUBLE)
RETURNS INT
DETERMINISTIC
MODIFIES SQL DATA
BEGIN
    DECLARE earth_radius_km DOUBLE DEFAULT 6371.00877;
    DECLARE grid_km DOUBLE DEFAULT 5.0;
    DECLARE slat1_deg DOUBLE DEFAULT 30.0;
    DECLARE slat2_deg DOUBLE DEFAULT 60.0;
    DECLARE olon_deg DOUBLE DEFAULT 126.0;
    DECLARE olat_deg DOUBLE DEFAULT 38.0;
    DECLARE xo_offset DOUBLE DEFAULT 210 / grid_km;
    DECLARE yo_offset DOUBLE DEFAULT 675 / grid_km;

    DECLARE pi_val DOUBLE DEFAULT ASIN(1.0) * 2.0;
    DECLARE deg_to_rad DOUBLE DEFAULT pi_val / 180.0;
    DECLARE re_grid DOUBLE;
    DECLARE sn_val DOUBLE;
    DECLARE sf_val DOUBLE;
    DECLARE ro_val DOUBLE;
    DECLARE ra_val DOUBLE;
    DECLARE theta DOUBLE;
    DECLARE xx DOUBLE;
    DECLARE yy DOUBLE;
    DECLARE gx INT;
    DECLARE gy INT;
    DECLARE gid INT;

    SET re_grid = earth_radius_km / grid_km;
    SET sn_val = LOG(COS(slat1_deg * deg_to_rad) / COS(slat2_deg * deg_to_rad))
        / LOG(TAN(pi_val * 0.25 + slat2_deg * deg_to_rad * 0.5)
        / TAN(pi_val * 0.25 + slat1_deg * deg_to_rad * 0.5));
    SET sf_val = TAN(pi_val * 0.25 + slat1_deg * deg_to_rad * 0.5);
    SET sf_val = POW(sf_val, sn_val) * COS(slat1_deg * deg_to_rad) / sn_val;
    SET ro_val = TAN(pi_val * 0.25 + olat_deg * deg_to_rad * 0.5);
    SET ro_val = re_grid * sf_val / POW(ro_val, sn_val);

    SET ra_val = TAN(pi_val * 0.25 + p_lat * deg_to_rad * 0.5);
    SET ra_val = re_grid * sf_val / POW(ra_val, sn_val);
    SET theta = p_lon * deg_to_rad - olon_deg * deg_to_rad;
    IF theta > pi_val THEN SET theta = theta - 2.0 * pi_val; END IF;
    IF theta < -pi_val THEN SET theta = theta + 2.0 * pi_val; END IF;
    SET theta = theta * sn_val;

    SET xx = ra_val * SIN(theta) + xo_offset;
    SET yy = ro_val - ra_val * COS(theta) + yo_offset;

    -- KMA grid number = FLOOR(value + 1.5). CAST(... AS SIGNED) rounds instead of truncating,
    -- so CAST(value + 0.5 AS SIGNED) lands on the neighbouring cell for half of all points.
    SET gx = FLOOR(xx + 1.5);
    SET gy = FLOOR(yy + 1.5);

    SELECT MIN(id) INTO gid
    FROM grid
    WHERE x = gx AND y = gy;

    IF gid IS NULL THEN
        INSERT INTO grid (x, y) VALUES (gx, gy);
        SET gid = LAST_INSERT_ID();
    END IF;

    RETURN gid;
END//
DELIMITER ;
""")

    image_values = ",\n".join(
        f"({image_id}, {sql_quote(url)}, NOW())" for image_id, url in image_sql_rows
    )
    mountain_sql = [
        "-- Generated local mountain image rows and base mountain rows.",
        "INSERT INTO images (id, image_url, created_at) VALUES",
        image_values,
        "ON DUPLICATE KEY UPDATE image_url = VALUES(image_url);",
        "",
    ]
    for mountain in sorted(mountains):
        meta = mountains[mountain]
        source_meta = mountain_meta.get(mountain, {})
        altitude, fallback_description = MOUNTAIN_META.get(mountain, (0, f"{mountain} 등산 코스 데이터입니다."))
        altitude = source_meta.get("altitude", altitude)
        description = source_meta.get("description", fallback_description)
        latitude, longitude = MOUNTAIN_LOCATION.get(meta["code"], (meta["lat"], meta["lon"]))
        image_id = mountain_image_ids.get(mountain)
        image_sql_value = str(image_id) if image_id is not None else "NULL"
        mountain_sql.append(f"""INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT {meta["code"]}, {sql_quote(mountain)}, {altitude}, {latitude}, {longitude}, {sql_quote(description)},
       ensure_grid_id({longitude}, {latitude}), {image_sql_value}
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = {meta["code"]});

UPDATE mountain
SET name = {sql_quote(mountain)},
    altitude = {altitude},
    latitude = {latitude},
    longitude = {longitude},
    description = {sql_quote(description)},
    grid_id = ensure_grid_id({longitude}, {latitude}),
    image_id = {image_sql_value}
WHERE code = {meta["code"]};
""")
    write(initdb / "01_images_and_mountains.sql", "\n".join(mountain_sql))

    course_values = ",\n".join(
        f"({image_id}, {sql_quote(url)}, NOW())" for image_id, url in course_image_rows
    )
    write(initdb / "02_course_images.sql", "\n".join([
        "-- Generated local course SVG image rows.",
        "INSERT INTO images (id, image_url, created_at) VALUES",
        course_values,
        "ON DUPLICATE KEY UPDATE image_url = VALUES(image_url);",
        "",
    ]))

    codes = ", ".join(str(mountains[name]["code"]) for name in sorted(mountains))
    course_sql = [
        "-- Generated by tools/build_local_init_data.py",
        "-- 코스 지점은 지우고 다시 넣지만, 코스는 지우지 않고 값만 갱신한다. 다른 표가 코스 번호를 저장하므로 번호가 바뀌면 안 된다.",
        "-- 코스는 산과 이름으로 찾는다. 원본에서 코스를 빼거나 이름을 바꿔도 예전 코스는 지워지지 않으니 따로 정리해야 한다.",
        "DELETE cp FROM course_point cp JOIN course c ON c.id = cp.course_id JOIN mountain m ON m.id = c.mountain_id WHERE m.code IN (" + codes + ");",
        "",
    ]
    for path in course_files:
        text = nfc(path.read_text())
        text = re.sub(r"```sql|```", "", text)
        text = strip_function_definitions(text)
        text = filter_missing_image_courses(text, skipped_image_ids)
        text = update_existing_courses(text)
        course_sql.append(f"-- Source: {path.name}")
        course_sql.append(text.strip())
        course_sql.append("")
    write(initdb / "03_courses_and_points.sql", "\n".join(course_sql))

    all_sql = [
        "SOURCE initdb/00_grid_function.sql;",
        "SOURCE initdb/01_images_and_mountains.sql;",
        "SOURCE initdb/02_course_images.sql;",
        "SOURCE initdb/03_courses_and_points.sql;",
        # 04는 tools/build_course_highest_points.py가 03을 읽어 만든다. 03을 다시 만들면 그것도 다시 실행한다.
        "SOURCE initdb/04_course_highest_points.sql;",
        "",
    ]
    write(initdb / "99_all.sql", "\n".join(all_sql))

    manifest = [
        "kind,id,mountain,course_name,url",
        *[
            f"mountain,{mountain_image_ids[name]},{name},,/storage/mountain/{name}{mountain_image_map[name].suffix.lower()}"
            for name in sorted(mountains)
            if name in mountain_image_ids
        ],
        *[f"course,{item['image_id']},{item['mountain']},{item['name']},{url}" for item, (_, url) in zip(
            sorted(courses, key=lambda value: value["image_id"]), course_image_rows
        )],
    ]
    write(initdb / "asset_manifest.csv", "\n".join(manifest) + "\n")

    skipped_report = initdb / "skipped_course_svgs.txt"
    placeholder_report = initdb / "placeholder_course_svgs.txt"
    old_missing_report = initdb / "missing_course_svgs.txt"
    if missing_svgs:
        write(skipped_report, "\n".join(missing_svgs) + "\n")
    elif skipped_report.exists():
        skipped_report.unlink()
    if placeholder_report.exists():
        placeholder_report.unlink()
    if old_missing_report.exists():
        old_missing_report.unlink()
    missing_mountain_report = initdb / "missing_mountain_images.txt"
    if missing_mountain_images:
        write(missing_mountain_report, "\n".join(missing_mountain_images) + "\n")
    elif missing_mountain_report.exists():
        missing_mountain_report.unlink()

    print(f"Generated SQL in {initdb}")
    print(f"Copied/generated assets in {storage}")
    print(
        f"Mountains: {len(mountains)}, mountain images: {len(mountain_image_ids)}, "
        f"course images: {len(course_image_rows)}, skipped courses without SVG: {len(missing_svgs)}"
    )


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", default="/Users/genius00hwan/Downloads/today-up-init")
    parser.add_argument("--repo", default=str(Path(__file__).resolve().parents[1]))
    args = parser.parse_args()
    build(Path(args.source), Path(args.repo))


if __name__ == "__main__":
    main()
