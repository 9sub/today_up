package org.example.todayup.forecast.presentation;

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
class ForecastControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsSearchDateOptionsUntilThreeDaysLater() throws Exception {
        mockMvc.perform(get("/api/card/search/dates").param("baseDate", "2026-06-23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].date").value("2026-06-23"))
                .andExpect(jsonPath("$[0].label").value("오늘"))
                .andExpect(jsonPath("$[3].date").value("2026-06-26"))
                .andExpect(jsonPath("$[3].label").value("3일 후"));
    }

    @Test
    void returnsEmptyMountainCardsWhenMountainDataIsNotSeededYet() throws Exception {
        mockMvc.perform(get("/api/card/mountain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }
}
