package org.example.todayup.mock;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@SpringBootTest
class MockApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsMountainCards() throws Exception {
        mockMvc.perform(get("/api/mock/card/mountain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].mountainId").value(1))
                .andExpect(jsonPath("$[0].weatherMetric.sky").value("SUNNY"));
    }

    @Test
    void returnsCourseForecast() throws Exception {
        mockMvc.perform(get("/api/mock/card/course/101/forecast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startCard.temperature").value(22.0))
                .andExpect(jsonPath("$.recommendComment").exists());
    }

    @Test
    void returnsReportsAsArray() throws Exception {
        mockMvc.perform(get("/api/mock/card/interaction/report/101").param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportId").value(1))
                .andExpect(jsonPath("$[0].weatherKeywords[0]").value("맑음"));
    }
}
