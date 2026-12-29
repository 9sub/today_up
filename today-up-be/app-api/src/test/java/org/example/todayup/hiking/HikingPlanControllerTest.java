package org.example.todayup.hiking;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.example.todayup.auth.jwt.JwtGenerator;
import org.example.todayup.user.domain.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(HikingTestData.class)
class HikingPlanControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HikingTestData data;
    @Autowired
    private JwtGenerator jwtGenerator;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    private String host;
    private Long courseId;
    private String link;
    private Integer first;
    private Integer second;

    @BeforeEach
    void setUp() throws Exception {
        host = login("민수");
        courseId = data.saveCourse();
        String body = create(host, "1월 산행", candidate(0), candidate(1))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        link = "/api/hiking-plans/" + JsonPath.read(body, "$.linkToken");
        first = JsonPath.read(body, "$.candidates[0].id");
        second = JsonPath.read(body, "$.candidates[1].id");
    }

    @Test
    void friendsChooseAndHostConfirms() throws Exception {
        String jiyoung = join("지영");
        String hyunwoo = join("현우");
        vote(first, jiyoung).andExpect(status().isNoContent());
        vote(second, jiyoung).andExpect(status().isNoContent());
        vote(second, hyunwoo).andExpect(status().isNoContent());
        call(delete(link + "/candidates/" + first + "/vote").header("X-Participant-Token", jiyoung))
                .andExpect(status().isNoContent());

        call(get(link).header("X-Participant-Token", hyunwoo))
                .andExpect(jsonPath("$.title").value("1월 산행"))
                .andExpect(jsonPath("$.hostName").value("민수"))
                .andExpect(jsonPath("$.host").value(false))
                .andExpect(jsonPath("$.participants[*].name", contains("지영", "현우")))
                .andExpect(jsonPath("$.candidates[0].mountainName").value("속리산"))
                .andExpect(jsonPath("$.candidates[0].courseName").value("법주사 왕복코스"))
                .andExpect(jsonPath("$.candidates[0].participantIds", empty()))
                .andExpect(jsonPath("$.candidates[1].participantIds", hasSize(2)))
                .andExpect(jsonPath("$.confirmedCandidateId", nullValue()));

        confirm(host, second).andExpect(status().isNoContent());
        confirm(host, second).andExpect(status().isNoContent());
        confirm(host, first).andExpect(status().isConflict());
        vote(first, jiyoung).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HIKING_005"));
        call(json(post(link + "/participants"), "{\"name\":\"서연\"}")).andExpect(status().isConflict());
        call(get("/api/users/me/hiking-plans").header("Authorization", host))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].host").value(true))
                .andExpect(jsonPath("$[0].confirmedCandidateId").value(second));

        call(delete(link + "/confirmation").header("Authorization", host)).andExpect(status().isNoContent());
        vote(first, jiyoung).andExpect(status().isNoContent());
    }

    @Test
    void onlyHostCanConfirmOrAddCandidates() throws Exception {
        String other = login("다른 사람");

        confirm(other, first).andExpect(status().isForbidden());
        call(delete(link + "/confirmation").header("Authorization", other)).andExpect(status().isForbidden());
        addCandidate(other, 5).andExpect(status().isForbidden());
        call(json(put(link + "/confirmation"), "{\"candidateId\":" + first + "}")).andExpect(status().isUnauthorized());
        call(get("/api/users/me/hiking-plans").header("Authorization", other)).andExpect(jsonPath("$", empty()));

        addCandidate(host, 1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HIKING_008"));
        addCandidate(host, 5).andExpect(status().isCreated());
        call(get(link)).andExpect(jsonPath("$.candidates", hasSize(3)));
    }

    @Test
    void tokenOfAnotherPlanCannotVote() throws Exception {
        String body = create(host, "다른 산행", candidate(0), candidate(1)).andReturn().getResponse().getContentAsString();
        String firstLink = link;
        link = "/api/hiking-plans/" + JsonPath.read(body, "$.linkToken");
        String otherToken = join("지영");
        Integer otherCandidate = JsonPath.read(body, "$.candidates[0].id");
        link = firstLink;

        vote(first, otherToken).andExpect(status().isUnauthorized());
        vote(first, "wrong").andExpect(status().isUnauthorized());
        call(put(link + "/candidates/" + first + "/vote")).andExpect(status().isUnauthorized());
        vote(otherCandidate, join("현우")).andExpect(status().isNotFound());
        confirm(host, otherCandidate).andExpect(status().isNotFound());
    }

    @Test
    void linkIsCaseSensitiveAndExpiredLoginCanStillRead() throws Exception {
        String token = link.substring(link.lastIndexOf('/') + 1);
        String swapped = token.chars()
                .map(c -> Character.isUpperCase(c) ? Character.toLowerCase(c) : Character.toUpperCase(c))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();

        call(get("/api/hiking-plans/" + swapped)).andExpect(status().isNotFound());
        call(get("/api/hiking-plans/{link}", "없는-링크")).andExpect(status().isNotFound());
        call(get(link).header("Authorization", "Bearer expired"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.host").value(false));
    }

    @Test
    void pastCandidatesAreViewOnly() throws Exception {
        String token = join("지영");
        entityManager.flush();
        jdbc.update("update hiking_candidate set start_at = now() - interval 1 day where id = ?", first);
        entityManager.clear();

        vote(first, token).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HIKING_006"));
        confirm(host, first).andExpect(status().isConflict());
        vote(second, token).andExpect(status().isNoContent());
        call(get(link))
                .andExpect(jsonPath("$.candidates[0].past").value(true))
                .andExpect(jsonPath("$.candidates[1].past").value(false));
    }

    @Test
    void rejectsWrongInput() throws Exception {
        create(host, " ", candidate(0), candidate(1)).andExpect(status().isBadRequest());
        create(host, "가".repeat(31), candidate(0), candidate(1)).andExpect(status().isBadRequest());
        create(host, "산행", candidate(0)).andExpect(status().isBadRequest());
        create(host, "산행", candidate(0), candidate(1), candidate(2), candidate(3), candidate(4), candidate(5))
                .andExpect(status().isBadRequest());
        create(host, "산행", candidate(0), candidate(0)).andExpect(status().isConflict());
        create(host, "산행", candidate(0), candidate(-20)).andExpect(status().isBadRequest());
        create(host, "산행", candidate(0), candidate(400)).andExpect(status().isBadRequest());
        create(host, "산행", candidate(0), "{}").andExpect(status().isBadRequest());
        create(host, "산행", candidate(0), candidate(1).replace("\"courseId\":" + courseId, "\"courseId\":0"))
                .andExpect(status().isNotFound());
        create("Bearer wrong", "산행", candidate(0), candidate(1)).andExpect(status().isUnauthorized());
        call(json(post(link + "/participants"), "{}")).andExpect(status().isBadRequest());
        call(json(post(link + "/participants"), "{\"name\":\"열한글자가넘는아주긴이름\"}")).andExpect(status().isBadRequest());
    }

    private String login(String nickname) {
        return "Bearer " + jwtGenerator.createAccessToken(data.saveUser(nickname), Role.NORMAL).accessToken();
    }

    private String candidate(int day) {
        return "{\"courseId\":" + courseId + ",\"startAt\":\"" + HikingTestData.START.plusDays(day) + "\"}";
    }

    private ResultActions create(String authorization, String title, String... candidates) throws Exception {
        return call(json(post("/api/hiking-plans").header("Authorization", authorization),
                "{\"title\":\"" + title + "\",\"candidates\":[" + String.join(",", candidates) + "]}"));
    }

    private ResultActions addCandidate(String authorization, int day) throws Exception {
        return call(json(post(link + "/candidates").header("Authorization", authorization), candidate(day)));
    }

    private ResultActions confirm(String authorization, Integer candidateId) throws Exception {
        return call(json(put(link + "/confirmation").header("Authorization", authorization),
                "{\"candidateId\":" + candidateId + "}"));
    }

    private ResultActions vote(Integer candidateId, String token) throws Exception {
        return call(put(link + "/candidates/" + candidateId + "/vote").header("X-Participant-Token", token));
    }

    private String join(String name) throws Exception {
        String body = call(json(post(link + "/participants"), "{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.participantToken");
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // 테스트 전체가 한 트랜잭션이라, 요청마다 DB에서 새로 읽도록 비운다.
    private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request);
    }
}
