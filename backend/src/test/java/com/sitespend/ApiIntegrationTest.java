package com.sitespend;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private String login(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    private long createProject(String finance, String budget) throws Exception {
        String body = mvc.perform(post("/api/projects").header("Authorization", finance)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test site\",\"client\":\"Acme\",\"budget\":" + budget + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private long submitExpense(String manager, long projectId, String amount) throws Exception {
        String body = mvc.perform(post("/api/projects/" + projectId + "/expenses").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Cement\",\"category\":\"MATERIALS\",\"amount\":" + amount + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    @Test
    void rejectsRequestsWithoutToken() throws Exception {
        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsWrongPassword() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"finance@sitespend.dev\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void approvedExpenseCountsAgainstBudget() throws Exception {
        String manager = login("manager@sitespend.dev");
        String finance = login("finance@sitespend.dev");
        long projectId = createProject(finance, "1000.00");
        long expenseId = submitExpense(manager, projectId, "400.00");

        mvc.perform(post("/api/expenses/" + expenseId + "/approve").header("Authorization", finance))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedBy").value("Sara Nabil"));

        mvc.perform(get("/api/projects/" + projectId).header("Authorization", manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(400.0))
                .andExpect(jsonPath("$.remaining").value(600.0));
    }

    @Test
    void blocksApprovalThatWouldExceedBudget() throws Exception {
        String manager = login("manager@sitespend.dev");
        String finance = login("finance@sitespend.dev");
        long projectId = createProject(finance, "500.00");
        long first = submitExpense(manager, projectId, "300.00");
        long second = submitExpense(manager, projectId, "250.00");

        mvc.perform(post("/api/expenses/" + first + "/approve").header("Authorization", finance))
                .andExpect(status().isOk());
        mvc.perform(post("/api/expenses/" + second + "/approve").header("Authorization", finance))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Approving this expense would exceed the project budget by 50.00"));
    }

    @Test
    void siteManagerCannotApproveOrCreateProjects() throws Exception {
        String manager = login("manager@sitespend.dev");
        String finance = login("finance@sitespend.dev");
        long projectId = createProject(finance, "1000.00");
        long expenseId = submitExpense(manager, projectId, "100.00");

        mvc.perform(post("/api/expenses/" + expenseId + "/approve").header("Authorization", manager))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/projects").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"client\":\"Y\",\"budget\":10}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotReviewTheSameExpenseTwice() throws Exception {
        String manager = login("manager@sitespend.dev");
        String finance = login("finance@sitespend.dev");
        long projectId = createProject(finance, "1000.00");
        long expenseId = submitExpense(manager, projectId, "100.00");

        mvc.perform(post("/api/expenses/" + expenseId + "/reject").header("Authorization", finance)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"No receipt attached\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(post("/api/expenses/" + expenseId + "/approve").header("Authorization", finance))
                .andExpect(status().isConflict());
    }

    @Test
    void validatesExpenseInput() throws Exception {
        String manager = login("manager@sitespend.dev");
        String finance = login("finance@sitespend.dev");
        long projectId = createProject(finance, "1000.00");

        JsonNode error = json.readTree(mvc.perform(post("/api/projects/" + projectId + "/expenses")
                        .header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"\",\"category\":\"MATERIALS\",\"amount\":-5}"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString());
        assertTrue(error.get("fieldErrors").has("amount"));
        assertTrue(error.get("fieldErrors").has("description"));
    }
}
