"""읍면동(과 높이)이 어느 기상특보 구역인지 정한다. 특보구역을 다루는 두 도구가 함께 쓴다.

기준은 기상청 특보구역 안내다. https://www.weather.go.kr/w/forecast/guide/wrn-area.do
구역 이름은 기상청 API허브 특보구역 목록(wrn_reg.php)의 이름을 그대로 쓴다.
표에 없는 시군구는 시군 전체가 한 구역이다.
"""
import json
import re
from pathlib import Path

JEJU_MOUNTAIN_M = 600
JEJU_MIDDLE_M = 200
GURYE_MOUNTAIN_M = 300
GURYE_MOUNTAIN_TOWNS = {"토지면", "마산면", "광의면", "산동면"}

# 나뉜 시군: (따로 적지 않은 읍면동의 구역, {구역: 읍면동}).
# 기상청 표에는 법정동으로 적힌 곳이 있어, 경계 자료의 행정동으로 바꿔 적었다(동해·속초·파주).
DIVIDED = {
    "동해시": ("동해평지", {"동해산지": "삼화동"}),
    "삼척시": ("삼척평지", {"삼척산지": "도계읍 미로면 하장면 노곡면 가곡면 신기면"}),
    "속초시": ("속초평지", {"속초산지": "대포동 노학동"}),
    "강원특별자치도 고성군": ("고성평지", {"고성산지": "간성읍"}),  # 기상청 표의 수동면은 경계 자료에 없다
    "양양군": ("양양평지", {"양양산지": "강현면 서면 현북면"}),
    "평창군": ("평창평지", {"평창산지": "진부면 대관령면"}),
    "강릉시": ("강릉평지", {"강릉산지": "연곡면 성산면 왕산면"}),
    "정선군": ("정선평지", {"정선산지": "여량면 임계면 북평면 화암면 사북읍 고한읍"}),
    "홍천군": ("홍천평지", {"홍천산지": "내면"}),
    "양구군": ("양구평지", {"양구산지": "해안면"}),
    "인제군": ("인제평지", {"인제산지": "서화면 북면 기린면 상남면"}),
    "파주시": ("파주남부", {"파주동북부": "문산읍 법원읍 파주읍 적성면 파평면", "파주서북부": "장단면"}),
    "용인시처인구": ("용인동북부", {"용인남부": "이동읍 남사읍 원삼면 백암면"}),
    "여주시": ("여주동남부", {"여주서부": "산북면 금사면 흥천면 대신면 세종대왕면"}),
    "양평군": ("양평서부", {"양평동부": "단월면 청운면 양동면 지평면 용문면"}),
    "옹진군": ("옹진", {"백령도.대청도": "백령면 대청면", "연평도.우도": "연평면"}),
    "청주시상당구": ("청주서부", {"청주동부": "낭성면 미원면 가덕면 남일면 문의면"}),
    "홍성군": ("홍성동부", {"홍성서부": "은하면 결성면 서부면 갈산면 구항면"}),
    "세종시": ("세종남부", {"세종북부": "소정면 전의면 전동면 조치원읍"}),
    "김천시": ("김천북부", {"김천남부": "조마면 구성면 지례면 부항면 대덕면 증산면"}),
    "안동시": ("안동서부", {"안동북부": "도산면 예안면 녹전면 와룡면 북후면", "안동동남부": "임동면 길안면 임하면 남선면"}),
    "영양군": ("영양평지", {"영양산지": "수비면 일월면"}),
    "봉화군": ("봉화평지", {"봉화산지": "석포면 소천면 재산면"}),
    "울진군": ("울진평지", {"울진산지": "금강송면"}),
    "경주시": ("경주중북부", {"경주동부": "감포읍 문무대왕면 양남면", "경주남부": "외동읍 내남면", "경주서부": "건천읍 산내면 서면"}),
    "달성군": ("달성남부", {"달성북부": "다사읍 하빈면"}),
    "부안군": ("부안(위도면 제외)", {"부안위도면": "위도면"}),
    "군산시": ("군산(옥도면 제외)", {"군산옥도면(어청도 제외)": "옥도면"}),
    "신안군": ("신안(흑산면 제외)", {"흑산도.홍도": "흑산면"}),
    "여수시": ("여수", {"거문도.초도": "삼산면"}),
    "영광군": ("영광(낙월면 제외)", {"영광낙월면": "낙월면"}),
    "나주시": ("나주서북부", {"나주동남부": "세지면 봉황면 다도면"}),
    "곡성군": ("곡성북부", {"곡성남부": "석곡면 목사동면 죽곡면"}),
    "고흥군": ("고흥남부", {"고흥북부": "고흥읍 두원면 점암면 과역면 남양면 동강면 대서면"}),
    "해남군": ("해남북부", {"해남남부": "화산면 현산면 송지면 북평면 북일면"}),
    "무안군": ("무안북부", {"무안남부": "일로읍 삼향읍 몽탄면"}),
    "하동군": ("하동남부", {"하동북부": "화개면 청암면 악양면"}),
    "산청군": ("산청북부", {"산청서남부": "삼장면 시천면", "산청동남부": "단성면 신안면 생비량면 신등면"}),
    "함양군": ("함양중부", {"함양서북부": "서상면 서하면"}),
    "거창군": ("거창남부", {"거창북부": "주상면 웅양면 고제면 북상면 위천면 가북면"}),
    "합천군": ("합천중부", {"합천서북부": "가야면 야로면 묘산면 봉산면 대병면", "합천남부": "쌍백면 삼가면 가회면"}),
}
DIVIDED = {city: (rest, {town: name for name, towns in parts.items() for town in towns.split()})
           for city, (rest, parts) in DIVIDED.items()}

# 구가 있는 곳: {구역: 구}. 광역시에서 따로 적지 않은 시도는 시 전체가 한 구역이다.
DISTRICTS = {
    "서울": {"서울동남권": "강동구 송파구 강남구 서초구",
           "서울동북권": "도봉구 노원구 강북구 성북구 동대문구 중랑구 성동구 광진구",
           "서울서남권": "강서구 양천구 구로구 영등포구 동작구 관악구 금천구",
           "서울서북권": "은평구 종로구 마포구 서대문구 중구 용산구"},
    # 2026년 7월에 바뀐 구 이름이다.
    "인천": {"인천영종": "영종구", "인천남부": "제물포구 미추홀구 연수구 남동구", "인천북부": "서해구 검단구 부평구 계양구"},
    "대구": {"대구중부": "중구 동구 서구 남구 북구 수성구 달서구"},
    "부산": {"부산동부": "기장군 해운대구 수영구 남구",
           "부산중부": "금정구 북구 동래구 연제구 부산진구 사상구",
           "부산서부": "강서구 사하구 영도구 서구 동구 중구"},
    "울산": {"울산동부": "북구 동구 중구 남구", "울산서부": "울주군"},
    "전남광주": {"광주서부": "광산구", "광주동부": "동구 서구 남구 북구"},
    "대전": {"대전": "동구 중구 서구 유성구 대덕구"},
    "경기": {"용인서북부": "용인시기흥구 용인시수지구"},
    "충청북도": {"청주서부": "청주시청원구 청주시흥덕구 청주시서원구"},
}
DISTRICTS = {province: {district: name for name, districts in parts.items() for district in districts.split()}
             for province, parts in DISTRICTS.items()}

JEJU_COAST = {
    "제주시": ("제주시북부", {"한림읍": "제주시서부", "한경면": "제주시서부", "구좌읍": "제주시동부", "우도면": "제주시동부"}),
    "서귀포시": ("서귀포시남부", {"대정읍": "서귀포시서부", "성산읍": "서귀포시동부", "표선면": "서귀포시동부"}),
}

# 읍면동보다 작게(리·섬) 나뉜 곳: {읍면동: [(구역, 섬이 들어가는 경도·위도 범위)]}.
# 범위 안에 통째로 들어가는 땅만 그 구역이고, 나머지는 읍면동의 구역을 따른다.
# 연평도.우도에 드는 강화군 우도는 경계 자료에 없다.
ISLANDS = {
    "충청남도 보령시 오천면": [("보령도서", (125.9, 36.1, 126.47, 36.45))],
    "전북특별자치도 군산시 옥도면": [("군산어청도", (125.9, 36.05, 126.05, 36.2))],
    "전남광주통합특별시 완도군 청산면": [("완도여서도", (126.85, 33.9, 127.0, 34.05))],
}
# 섬이 나뉘어 이름 뒤에 설명이 붙은 구역.
WHOLE_CITY_NAMES = {"보령": "보령(도서제외)", "완도": "완도(여서도 제외)", "울릉": "울릉도.독도"}


def is_split_by_height(town_name):
    return town_name.startswith("제주") or " 구례군 " in f" {town_name} "


def region_name(town_name, elevation=None):
    """읍면동 이름을 특보구역 이름으로 바꾼다. 높이는 제주도와 구례군에서만 쓴다."""
    parts = town_name.split()
    province, city, town = parts[0], parts[1], parts[-1]
    if province.startswith("세종"):
        city = "세종시"
    if province.startswith("제주"):
        if town == "추자면":
            return "추자도"
        if elevation >= JEJU_MOUNTAIN_M:
            return "제주도산지"
        if elevation >= JEJU_MIDDLE_M and town != "우도면":
            return f"{city}중산간"
        rest, coast = JEJU_COAST[city]
        return coast.get(town, rest)
    if city == "구례군":
        high = town in GURYE_MOUNTAIN_TOWNS and elevation >= GURYE_MOUNTAIN_M
        return "구례산간" if high else "구례평지"
    divided = DIVIDED.get(f"{province} {city}") or DIVIDED.get(city)
    if divided:
        rest, towns = divided
        return towns.get(town, rest)
    districts = next((names for prefix, names in DISTRICTS.items() if province.startswith(prefix)), {})
    if city in districts:
        return districts[city]
    if city.endswith("구"):
        # 수원시장안구처럼 일반구는 시로 합친다. 광역시의 구가 여기까지 오면 표에 빠진 것이다.
        if "시" not in city[:-1]:
            raise ValueError(f"구역을 정하지 않은 구: {town_name}")
        city = city[:city.index("시") + 1]
    name = city[:-1]
    return WHOLE_CITY_NAMES.get(name, name)


# 여러 구역으로 나뉜 시군의 구역 번호는 대개 앞 여섯 자리가 같다. 그렇지 않은 곳: {시군: 구역 이름들}
SPREAD_CITIES = {
    "서울시": ["서울동남권", "서울동북권", "서울서남권", "서울서북권"],
    "부산시": ["부산동부", "부산중부", "부산서부"],
    "울산시": ["울산동부", "울산서부"],
    "옹진군": ["옹진", "백령도.대청도", "연평도.우도"],
    "신안군": ["신안(흑산면 제외)", "흑산도.홍도"],
    "여수시": ["여수", "거문도.초도"],
    # 제주도산지는 두 시에 걸쳐 있다.
    "제주시": ["제주시북부", "제주시서부", "제주시동부", "제주시중산간", "추자도", "제주도산지"],
    "서귀포시": ["서귀포시남부", "서귀포시서부", "서귀포시동부", "서귀포시중산간", "제주도산지"],
}
# 구역 이름에서 시군 이름을 그대로 가져올 수 없는 곳: {번호 앞 여섯 자리: 시군}
# 광주는 경기도 광주시와, 강원도 고성군은 경상남도 고성군과 헷갈리지 않게 적는다.
CITY_NAMES = {"L10222": "고성군(강원)", "L10319": "보령시", "L10832": "함양군", "L11101": "인천시", "L11701": "세종시", "L11801": "광주광역시"}


def split_cities(region_ids, full_names):
    """여러 구역으로 나뉜 시군과 그 구역 번호. [{"name": 시군, "regionIds": [번호]}]. 지도에는 첫 구역에 시군 이름을 적는다."""
    cities = [{"name": city, "regionIds": [region_ids[name] for name in names]}
              for city, names in SPREAD_CITIES.items()]
    spread = {region_id for city in cities for region_id in city["regionIds"]}
    groups = {}
    for region_id in sorted(set(region_ids.values()) - spread):
        groups.setdefault(region_id[:6], []).append(region_id)
    for prefix, ids in groups.items():
        if len(ids) > 1:
            # 고흥군남부 → 고흥군
            name = CITY_NAMES.get(prefix) or re.match(r".+?[시군]", full_names[ids[0]])[0]
            cities.append({"name": name, "regionIds": ids})
    return cities


def read_full_names(path: Path):
    """구역 번호마다 API가 특보에 적어 주는 이름. 예: 고흥군남부"""
    return {row["REG_ID"]: row["REG_NAME"].strip() for row in json.loads(path.read_text(encoding="utf-8"))}


def read_region_ids(path: Path, now: str):
    """지금 유효한, 더 나뉘지 않은 육상 구역의 {이름: 번호}. 특보는 이 구역들에만 나온다."""
    rows = [row for row in json.loads(path.read_text(encoding="utf-8"))
            if row["REG_ID"].startswith("L") and row["TM_ST"] <= now < row["TM_ED"]]
    parents = {row["REG_UP"] for row in rows}
    ids = {}
    for row in rows:
        if row["REG_ID"] in parents:
            continue
        name = row["REG_KO"].strip()
        if name in ids:
            raise ValueError(f"이름이 같은 특보구역이 둘 있음: {name}")
        ids[name] = row["REG_ID"]
    return ids
