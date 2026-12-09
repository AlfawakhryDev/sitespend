package com.sitespend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** With the monthly cap at zero, AI features refuse politely and nothing is sent to the model. */
@SpringBootTest(properties = "app.ai.monthly-cap-usd=0")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StubAi.class)
class AiCapTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void askIsRefusedOnceTheMonthlyBudgetIsSpent() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"finance@sitespend.dev\",\"password\":\"demo1234\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + json.readTree(body).get("token").asText();

        mvc.perform(post("/api/ai/ask").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How much did we spend?\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("AI features are paused for the rest of the month (budget reached)."));
    }
}
