package com.tuition.feetracker.report;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the URLs themselves. "/api/dues/months" and "/api/dues/{id}" share a prefix, so make sure they do not clash. */
@SpringBootTest
@AutoConfigureMockMvc
class ReportEndpointsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "ADMIN")
    void monthsEndpointAnswersWithAListAndIsNotTakenForADueId() throws Exception {
        mockMvc.perform(get("/api/dues/months"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void aNonNumericDueIdIsStillABadRequest() throws Exception {
        mockMvc.perform(get("/api/dues/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void batchDashboardAnswersWithAListAndNeedsAValidMonth() throws Exception {
        mockMvc.perform(get("/api/dashboard/batches").param("month", "2097-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/api/dashboard/batches").param("month", "not-a-month"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/dashboard/batches"))
                .andExpect(status().isBadRequest());   // month is required
    }

    @Test
    void batchDashboardNeedsALogin() throws Exception {
        mockMvc.perform(get("/api/dashboard/batches").param("month", "2097-01"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void monthsEndpointNeedsALogin() throws Exception {
        mockMvc.perform(get("/api/dues/months"))
                .andExpect(status().isUnauthorized());
    }
}
