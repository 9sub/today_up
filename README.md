1# 오늘 오름

_수환, 규섭, ~~예린~~_ 

## Docker 실행

루트 디렉터리에서 백엔드, 워커, 프론트엔드, MySQL, 모니터링 스택을 함께 실행합니다.

```bash
docker compose up --build
```

백엔드 스키마 생성이 끝나면 `today-up-be/initdb/99_all.sql`이 자동으로 실행되어 로컬 초기 데이터가 적재됩니다.
이후 `POST /api/dev/forecasts/seed-all`도 자동 실행되어 개발용 예보 데이터가 적재됩니다.
AI 준비물 추천 결과는 Redis에 캐시되며 기본 TTL은 4시간입니다. 필요하면 `AI_PACKING_CACHE_TTL=PT6H`처럼 조정할 수 있습니다.
OpenAI 직접 호출을 사용할 때는 루트 `.env`에 `OPENAI_API_KEY`를 넣고 `OPENAI_BASE_URL=https://api.openai.com/v1`로 둡니다.

- Frontend: http://localhos1t:5173
- Backend API: http://localhost:18081
- Redis: localhost:16379
- Swagger UI: http://localhost:18081/swagger-ui
- Grafana: http://localhost:13000
- Prometheus: http://localhost:19090

## 일지

<a href = "https://far-jasmine-972.notion.site/DAY1_0515-361b7a564739808e9d22f9c7cfead6bf?source=copy_link">1주차(2026.05.15)</a>

<a href = "https://www.notion.so/DAY2_0522-368b7a5647398056a04eefdf9104b378?source=copy_link">2주차(2026.05.22)</a>

<a href = "https://far-jasmine-972.notion.site/DAY3_0529-36fb7a564739804d8bfddcad8dae96b1?source=copy_link">3주차(2026.05.29)</a>

<a href = "https://far-jasmine-972.notion.site/DAY4_0612-37db7a56473980de920ee08b9c889c47?source=copy_link">5주차(2026.06.12)</a>
