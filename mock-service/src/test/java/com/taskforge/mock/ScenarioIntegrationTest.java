package com.taskforge.mock;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ScenarioIntegrationTest {
    @Autowired private MockMvc mockMvc;

    @Test
    void failsConfiguredNumberOfCallsThenSucceeds() throws Exception {
        mockMvc.perform(put("/control/scenarios/payments.charge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"FAIL_N_THEN_SUCCEED\",\"failures\":2,\"delayMs\":0,\"responseBytes\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/payments/charge").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.call").value(1));
        mockMvc.perform(post("/payments/charge").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.call").value(2));
        mockMvc.perform(post("/payments/charge").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.call").value(3));
    }
}
