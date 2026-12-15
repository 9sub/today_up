-- 예전에 서버를 띄울 때마다 넣던 개발용 가짜 값을 지운다. 한 번만 실행하면 된다.
-- 새 버전을 띄우기 직전에 실행한다. 지운 값은 되돌릴 수 없다.
START TRANSACTION;

-- 가짜 예보만 적설량을 "0.0cm"로 적었다. 기상청에서 받은 예보는 눈이 없으면 "적설없음"으로 저장된다.
-- 이 중에는 나중에 기온과 강수량만 실제 값으로 바뀌고 강수확률과 적설량은 가짜로 남은 것도 있다.
DELETE FROM forecast
WHERE type = 'SHORT'
  AND snow_accumulation = '0.0cm';

-- 가짜 최저·최고 기온은 15 / 27에서 하루에 1도씩 오르는 값이다.
DELETE FROM daily_temperature
WHERE (lowest_temperature, highest_temperature) IN ((15, 27), (16, 28), (17, 29), (18, 30));

-- 예전에는 기상청이 주지 않은 최저·최고 기온을 0으로 저장했다. 진짜 0도와 구분할 수 없어 비운다.
-- 내일 이후의 진짜 0도는 새 버전이 뜨면서 수집할 때 다시 채워진다.
UPDATE daily_temperature SET lowest_temperature = NULL WHERE lowest_temperature = 0;
UPDATE daily_temperature SET highest_temperature = NULL WHERE highest_temperature = 0;

COMMIT;

-- 일출·일몰은 날짜와 산의 위치로 계산하므로 이 표는 더 이상 쓰지 않는다.
DROP TABLE IF EXISTS sun_time;
