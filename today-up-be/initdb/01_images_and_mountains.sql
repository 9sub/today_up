-- Generated local mountain image rows and base mountain rows.
INSERT INTO images (id, image_url, created_at) VALUES
(9, '/storage/mountain/가야산.jpeg', NOW()),
(7, '/storage/mountain/계룡산.jpeg', NOW()),
(10, '/storage/mountain/내장산.jpeg', NOW()),
(5, '/storage/mountain/덕유산.jpeg', NOW()),
(11, '/storage/mountain/무등산.jpeg', NOW()),
(12, '/storage/mountain/북한산.jpeg', NOW()),
(1, '/storage/mountain/설악산.jpeg', NOW()),
(13, '/storage/mountain/소백산.jpeg', NOW()),
(4, '/storage/mountain/속리산.jpeg', NOW()),
(6, '/storage/mountain/오대산.jpeg', NOW()),
(14, '/storage/mountain/월악산.jpeg', NOW()),
(15, '/storage/mountain/월출산.jpeg', NOW()),
(16, '/storage/mountain/주왕산.jpeg', NOW()),
(3, '/storage/mountain/지리산.jpeg', NOW()),
(8, '/storage/mountain/치악산.jpeg', NOW()),
(17, '/storage/mountain/태백산.jpeg', NOW()),
(2, '/storage/mountain/한라산.jpeg', NOW())
ON DUPLICATE KEY UPDATE image_url = VALUES(image_url);

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 88, '가야산', 1430, 35.823125, 128.120825, '가야산(伽倻山)은 대한민국 경상북도 성주군과 경상남도 합천군, 거창군에 걸쳐 있는 산이다.
가야산은 예로부터 소백산, 오대산과 함께 삼재(화재, 수재, 풍재)가 들지 않은 산으로 알려져 왔다.',
       ensure_grid_id(128.1414859, 35.8041194), 9
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 88);

UPDATE mountain
SET name = '가야산',
    altitude = 1430,
    latitude = 35.823125,
    longitude = 128.120825,
    description = '가야산(伽倻山)은 대한민국 경상북도 성주군과 경상남도 합천군, 거창군에 걸쳐 있는 산이다.
가야산은 예로부터 소백산, 오대산과 함께 삼재(화재, 수재, 풍재)가 들지 않은 산으로 알려져 왔다.',
    grid_id = ensure_grid_id(128.1414859, 35.8041194),
    image_id = 9
WHERE code = 88;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 53, '계룡산', 847, 36.3423, 127.2057, '계룡산(鷄龍山)은 충청남도 공주시와 계룡시 그리고 대전광역시 유성구에 걸쳐 있는 높이 845m의 한국의 화강암 산이다.
계룡산의 천왕봉과 연천봉, 삼불봉을 잇는 능선이 닭의 볏을 쓴 용을 닮았다하여 계룡산이라는 이름이 붙여졌다.',
       ensure_grid_id(127.2381391, 36.3585619), 7
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 53);

UPDATE mountain
SET name = '계룡산',
    altitude = 847,
    latitude = 36.3423,
    longitude = 127.2057,
    description = '계룡산(鷄龍山)은 충청남도 공주시와 계룡시 그리고 대전광역시 유성구에 걸쳐 있는 높이 845m의 한국의 화강암 산이다.
계룡산의 천왕봉과 연천봉, 삼불봉을 잇는 능선이 닭의 볏을 쓴 용을 닮았다하여 계룡산이라는 이름이 붙여졌다.',
    grid_id = ensure_grid_id(127.2381391, 36.3585619),
    image_id = 7
WHERE code = 53;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 75, '내장산', 763, 35.47832, 126.88919, '내장산(內藏山)은 전북특별자치도 정읍시와 순창군 경계에 있는 호남정맥의 산이다.
호남 지방의 5대 명산(지리산·월출산·천원산·방장산)과 한국 팔경 중 하나로서 500여 년 전부터 단풍 명소로 널리 알려졌으며, 내장사가 있다.',
       ensure_grid_id(126.9267832, 35.4894039), 10
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 75);

UPDATE mountain
SET name = '내장산',
    altitude = 763,
    latitude = 35.47832,
    longitude = 126.88919,
    description = '내장산(內藏山)은 전북특별자치도 정읍시와 순창군 경계에 있는 호남정맥의 산이다.
호남 지방의 5대 명산(지리산·월출산·천원산·방장산)과 한국 팔경 중 하나로서 500여 년 전부터 단풍 명소로 널리 알려졌으며, 내장사가 있다.',
    grid_id = ensure_grid_id(126.9267832, 35.4894039),
    image_id = 10
WHERE code = 75;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 77, '덕유산', 1614, 35.859067, 127.745839, '덕유산(德裕山)은 대한민국 전북특별자치도 무주군·장수군과 경상남도 거창군 ·함양군에 걸쳐 있는 높이 1,614m의 산이다.
덕유산의 깃대종에는 한국의 특산 동 · 식물인 구상나무, 금강모치가 있다.',
       ensure_grid_id(127.7449401, 35.8885099), 5
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 77);

UPDATE mountain
SET name = '덕유산',
    altitude = 1614,
    latitude = 35.859067,
    longitude = 127.745839,
    description = '덕유산(德裕山)은 대한민국 전북특별자치도 무주군·장수군과 경상남도 거창군 ·함양군에 걸쳐 있는 높이 1,614m의 산이다.
덕유산의 깃대종에는 한국의 특산 동 · 식물인 구상나무, 금강모치가 있다.',
    grid_id = ensure_grid_id(127.7449401, 35.8885099),
    image_id = 5
WHERE code = 77;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 65, '무등산', 1187, 35.124, 127.0089, '무등산(無等山)은 대한민국 광주광역시 및 전라남도 화순군 · 담양군에 걸쳐 있는 해발 1,187m의 호남정맥의 산이다.
광주의 옛 이름인 무진주에 있는 산이라 하여 무진악 또는 무악이라 불렀고, 대개 큰 산이 그렇듯 무속과 연관하여 무덤산, 무당산이라고도 했다.',
       ensure_grid_id(126.9557967, 35.1341116), 11
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 65);

UPDATE mountain
SET name = '무등산',
    altitude = 1187,
    latitude = 35.124,
    longitude = 127.0089,
    description = '무등산(無等山)은 대한민국 광주광역시 및 전라남도 화순군 · 담양군에 걸쳐 있는 해발 1,187m의 호남정맥의 산이다.
광주의 옛 이름인 무진주에 있는 산이라 하여 무진악 또는 무악이라 불렀고, 대개 큰 산이 그렇듯 무속과 연관하여 무덤산, 무당산이라고도 했다.',
    grid_id = ensure_grid_id(126.9557967, 35.1341116),
    image_id = 11
WHERE code = 65;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 40, '북한산', 836, 37.6587, 126.978, '북한산(北漢山)은 대한민국 서울특별시 강북구·도봉구·은평구·성북구·종로구와 경기도 고양시 덕양구·양주시·의정부시의 경계에 있는 높이 836.5m의 산으로,
이름은 조선 후기 시대 때의 한성의 북쪽이라는 뜻에서부터 유래되었다.',
       ensure_grid_id(126.9911133, 37.6581598), 12
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 40);

UPDATE mountain
SET name = '북한산',
    altitude = 836,
    latitude = 37.6587,
    longitude = 126.978,
    description = '북한산(北漢山)은 대한민국 서울특별시 강북구·도봉구·은평구·성북구·종로구와 경기도 고양시 덕양구·양주시·의정부시의 경계에 있는 높이 836.5m의 산으로,
이름은 조선 후기 시대 때의 한성의 북쪽이라는 뜻에서부터 유래되었다.',
    grid_id = ensure_grid_id(126.9911133, 37.6581598),
    image_id = 12
WHERE code = 40;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 1, '설악산', 1708, 38.119169, 128.465222, '설악산(雪嶽山)은 대한민국 강원특별자치도 속초시, 양양군, 인제군, 고성군에 걸쳐 있는 해발고도 1,708미터의 산이다.
대한민국에서는 한라산과 지리산 다음으로 높은 산이다.',
       ensure_grid_id(128.4489557, 38.0847366), 1
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 1);

UPDATE mountain
SET name = '설악산',
    altitude = 1708,
    latitude = 38.119169,
    longitude = 128.465222,
    description = '설악산(雪嶽山)은 대한민국 강원특별자치도 속초시, 양양군, 인제군, 고성군에 걸쳐 있는 해발고도 1,708미터의 산이다.
대한민국에서는 한라산과 지리산 다음으로 높은 산이다.',
    grid_id = ensure_grid_id(128.4489557, 38.0847366),
    image_id = 1
WHERE code = 1;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 107, '소백산', 1440, 36.9574, 128.4844, '소백산(小白山)은 대한민국 경상북도 영주시와 충청북도 단양군에 걸쳐 있는 편마암 산으로 일찍부터 태백산과 함께 신령시 되어 온 산이다.
삼재(화재 수재 풍재)가 들지 않은 산이라 하여 풍수의 명당으로 꼽혀 조선시대 병란과 기근을 피할 수 있는 십승지지(十勝之地)의 하나로 거론되기도 했다.',
       ensure_grid_id(128.4596523, 36.9882799), 13
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 107);

UPDATE mountain
SET name = '소백산',
    altitude = 1440,
    latitude = 36.9574,
    longitude = 128.4844,
    description = '소백산(小白山)은 대한민국 경상북도 영주시와 충청북도 단양군에 걸쳐 있는 편마암 산으로 일찍부터 태백산과 함께 신령시 되어 온 산이다.
삼재(화재 수재 풍재)가 들지 않은 산이라 하여 풍수의 명당으로 꼽혀 조선시대 병란과 기근을 피할 수 있는 십승지지(十勝之地)의 하나로 거론되기도 했다.',
    grid_id = ensure_grid_id(128.4596523, 36.9882799),
    image_id = 13
WHERE code = 107;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 57, '속리산', 1058, 36.543286, 127.870856, '속리산(俗離山)은 대한민국 충청북도 보은군과 괴산군, 경상북도 상주시와 문경시에 걸쳐 있는 높이 1,058m의 산이다.
높고 깊은 봉우리와 계곡이 절경을 이루고 있어 광명산(光明山), 미지산(彌智山), 소금강산(小金剛山)으로 불리기도 한다.',
       ensure_grid_id(127.8891062, 36.5714829), 4
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 57);

UPDATE mountain
SET name = '속리산',
    altitude = 1058,
    latitude = 36.543286,
    longitude = 127.870856,
    description = '속리산(俗離山)은 대한민국 충청북도 보은군과 괴산군, 경상북도 상주시와 문경시에 걸쳐 있는 높이 1,058m의 산이다.
높고 깊은 봉우리와 계곡이 절경을 이루고 있어 광명산(光明山), 미지산(彌智山), 소금강산(小金剛山)으로 불리기도 한다.',
    grid_id = ensure_grid_id(127.8891062, 36.5714829),
    image_id = 4
WHERE code = 57;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 3, '오대산', 1565, 37.7941, 128.5431, '오대산(五臺山)은 대한민국 강원특별자치도 강릉시와 평창군 및 홍천군 경계에 있는 높이 1,563m의 산이다.
기암들의 모습이 금강산을 보는 듯하다고 해서 소금강, 또 학의 날개를 펴는 형상을 했다고 해서 일명 청학산이라고도 불린다.',
       ensure_grid_id(128.5671632, 37.7872365), 6
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 3);

UPDATE mountain
SET name = '오대산',
    altitude = 1565,
    latitude = 37.7941,
    longitude = 128.5431,
    description = '오대산(五臺山)은 대한민국 강원특별자치도 강릉시와 평창군 및 홍천군 경계에 있는 높이 1,563m의 산이다.
기암들의 모습이 금강산을 보는 듯하다고 해서 소금강, 또 학의 날개를 펴는 형상을 했다고 해서 일명 청학산이라고도 불린다.',
    grid_id = ensure_grid_id(128.5671632, 37.7872365),
    image_id = 6
WHERE code = 3;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 59, '월악산', 1094, 36.886114, 128.105736, '월악산(月岳山)은 대한민국 충청북도 제천시, 충주시와 경상북도 문경시에 걸쳐 있는 높이 1,097m의 한국의 화강암 산이다.
산 아래에는 덕주산성(德周山城), 덕주사, 월광사, 월악궁, 월악신사 터가 남아 있다.',
       ensure_grid_id(128.0906071, 36.9009855), 14
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 59);

UPDATE mountain
SET name = '월악산',
    altitude = 1094,
    latitude = 36.886114,
    longitude = 128.105736,
    description = '월악산(月岳山)은 대한민국 충청북도 제천시, 충주시와 경상북도 문경시에 걸쳐 있는 높이 1,097m의 한국의 화강암 산이다.
산 아래에는 덕주산성(德周山城), 덕주사, 월광사, 월악궁, 월악신사 터가 남아 있다.',
    grid_id = ensure_grid_id(128.0906071, 36.9009855),
    image_id = 14
WHERE code = 59;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 62, '월출산', 749, 34.7667, 126.7041, '월출산(月出山)은 전라남도 영암군과 강진군에 걸쳐있는 산이다.
월출산이라는 이름은 ''달(月)이 뜨는(出) 산''라는 의미이다.',
       ensure_grid_id(126.7216452, 34.7754101), 15
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 62);

UPDATE mountain
SET name = '월출산',
    altitude = 749,
    latitude = 34.7667,
    longitude = 126.7041,
    description = '월출산(月出山)은 전라남도 영암군과 강진군에 걸쳐있는 산이다.
월출산이라는 이름은 ''달(月)이 뜨는(出) 산''라는 의미이다.',
    grid_id = ensure_grid_id(126.7216452, 34.7754101),
    image_id = 15
WHERE code = 62;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 105, '주왕산', 722, 36.3895, 129.1627, '주왕산(周王山)은 대한민국 경상북도 청송군 주왕산면에 위치하고 있는 산이다.
청송 유네스코 세계지질공원의 일부이다.',
       ensure_grid_id(129.140529, 36.3906927), 16
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 105);

UPDATE mountain
SET name = '주왕산',
    altitude = 722,
    latitude = 36.3895,
    longitude = 129.1627,
    description = '주왕산(周王山)은 대한민국 경상북도 청송군 주왕산면에 위치하고 있는 산이다.
청송 유네스코 세계지질공원의 일부이다.',
    grid_id = ensure_grid_id(129.140529, 36.3906927),
    image_id = 16
WHERE code = 105;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 86, '지리산', 1915, 35.3371, 127.7306, '지리산(智異山)은 경상남도의 하동군, 함양군, 산청군, 전라남도의 구례군, 전북특별자치도의 남원시 등 3개 도, 5개 시군에 걸쳐있는 산이며 백두대간의 종점이다.
1967년 최초의 대한민국의 국립공원으로 지정되었으며 대한민국에서는 가장 넓은 면적을 지닌 산악형 국립공원이다.',
       ensure_grid_id(127.6797034, 35.3586159), 3
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 86);

UPDATE mountain
SET name = '지리산',
    altitude = 1915,
    latitude = 35.3371,
    longitude = 127.7306,
    description = '지리산(智異山)은 경상남도의 하동군, 함양군, 산청군, 전라남도의 구례군, 전북특별자치도의 남원시 등 3개 도, 5개 시군에 걸쳐있는 산이며 백두대간의 종점이다.
1967년 최초의 대한민국의 국립공원으로 지정되었으며 대한민국에서는 가장 넓은 면적을 지닌 산악형 국립공원이다.',
    grid_id = ensure_grid_id(127.6797034, 35.3586159),
    image_id = 3
WHERE code = 86;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 5, '치악산', 1288, 37.365167, 128.055611, '치악산(雉岳山)은 대한민국 강원특별자치도 원주시와 횡성군의 경계에 있는 산이다.
주능선 서쪽이 급경사를 이루고 있으며 동쪽은 비교적 완만한 경사를 이루고 있다.',
       ensure_grid_id(128.0465129, 37.4046986), 8
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 5);

UPDATE mountain
SET name = '치악산',
    altitude = 1288,
    latitude = 37.365167,
    longitude = 128.055611,
    description = '치악산(雉岳山)은 대한민국 강원특별자치도 원주시와 횡성군의 경계에 있는 산이다.
주능선 서쪽이 급경사를 이루고 있으며 동쪽은 비교적 완만한 경사를 이루고 있다.',
    grid_id = ensure_grid_id(128.0465129, 37.4046986),
    image_id = 8
WHERE code = 5;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 7, '태백산', 1567, 37.0964, 128.9161, '태백산(太白山)은 대한민국 강원특별자치도 영월군, 정선군, 태백시, 경상북도 봉화군 경계에 있는 높이 1,567m의 산이다.
일찍이 민족의 영산으로 일컬어 오며 신라 때부터 여기서 관리와 백성들이 천제를 지내왔다.',
       ensure_grid_id(128.9079942, 37.1204346), 17
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 7);

UPDATE mountain
SET name = '태백산',
    altitude = 1567,
    latitude = 37.0964,
    longitude = 128.9161,
    description = '태백산(太白山)은 대한민국 강원특별자치도 영월군, 정선군, 태백시, 경상북도 봉화군 경계에 있는 높이 1,567m의 산이다.
일찍이 민족의 영산으로 일컬어 오며 신라 때부터 여기서 관리와 백성들이 천제를 지내왔다.',
    grid_id = ensure_grid_id(128.9079942, 37.1204346),
    image_id = 17
WHERE code = 7;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 112, '팔공산', 1193, 36.016389, 128.695, '팔공산(八公山)은 대한민국 대구광역시 동구와 군위군, 경상북도 경산시와 영천시 그리고 칠곡군에 넓게 걸쳐 있는 태백산맥 줄기의 산이다.
삼국시대부터 신라인들이 "아버지의 산(부악, 父岳)" 또는 "중심이 되는 산(중악, 中岳)"으로 신성시하며, 하늘에 제사를 지내던 산이다.',
       ensure_grid_id(128.6809694, 35.9931214), NULL
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 112);

UPDATE mountain
SET name = '팔공산',
    altitude = 1193,
    latitude = 36.016389,
    longitude = 128.695,
    description = '팔공산(八公山)은 대한민국 대구광역시 동구와 군위군, 경상북도 경산시와 영천시 그리고 칠곡군에 넓게 걸쳐 있는 태백산맥 줄기의 산이다.
삼국시대부터 신라인들이 "아버지의 산(부악, 父岳)" 또는 "중심이 되는 산(중악, 中岳)"으로 신성시하며, 하늘에 제사를 지내던 산이다.',
    grid_id = ensure_grid_id(128.6809694, 35.9931214),
    image_id = NULL
WHERE code = 112;

INSERT INTO mountain (code, name, altitude, latitude, longitude, description, grid_id, image_id)
SELECT 118, '한라산', 1950, 33.360983, 126.535581, '한라산(漢拏山)은 대한민국 제주특별자치도 중앙부에 있는 해발 1,947.06m의 화산으로, 제주도의 면적 대부분을 차지하고 있다.
정상에 백록담이라는 화산호가 있는데, 백록담이라는 이름은 흰 사슴이 물을 먹는 곳이라는 뜻에서 왔다고 전해진다.',
       ensure_grid_id(126.6190896, 33.3848477), 2
WHERE NOT EXISTS (SELECT 1 FROM mountain WHERE code = 118);

UPDATE mountain
SET name = '한라산',
    altitude = 1950,
    latitude = 33.360983,
    longitude = 126.535581,
    description = '한라산(漢拏山)은 대한민국 제주특별자치도 중앙부에 있는 해발 1,947.06m의 화산으로, 제주도의 면적 대부분을 차지하고 있다.
정상에 백록담이라는 화산호가 있는데, 백록담이라는 이름은 흰 사슴이 물을 먹는 곳이라는 뜻에서 왔다고 전해진다.',
    grid_id = ensure_grid_id(126.6190896, 33.3848477),
    image_id = 2
WHERE code = 118;
