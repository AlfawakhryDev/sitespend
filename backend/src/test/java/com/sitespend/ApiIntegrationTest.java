package com.sitespend;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StubAi.class)
class ApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private JsonNode body(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String login(String email, String password) throws Exception {
        JsonNode res = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()));
        return "Bearer " + res.get("token").asText();
    }

    private String signup(String company) throws Exception {
        String email = "owner-" + UUID.randomUUID() + "@example.com";
        JsonNode res = body(mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\"" + company + "\",\"fullName\":\"Owner\",\"email\":\"" + email
                                + "\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("OWNER")));
        return "Bearer " + res.get("token").asText();
    }

    private long createProject(String token, String budget) throws Exception {
        return body(mvc.perform(post("/api/projects").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test site\",\"client\":\"Acme\",\"budget\":" + budget + "}"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private long submit(String token, long projectId, String amount, String date) throws Exception {
        String dateField = date == null ? "" : ",\"expenseDate\":\"" + date + "\"";
        return body(mvc.perform(post("/api/projects/" + projectId + "/expenses").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Cement\",\"vendor\":\"Suez Cement\",\"category\":\"MATERIALS\","
                                + "\"amount\":" + amount + dateField + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))).get("id").asLong();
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
    void demoCompanyIsSeededWithHistory() throws Exception {
        String finance = login("finance@sitespend.dev", "demo1234");
        mvc.perform(get("/api/dashboard").header("Authorization", finance))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectCount").value(greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.monthly.length()").value(6))
                .andExpect(jsonPath("$.flaggedCount").value(greaterThanOrEqualTo(1)));
    }

    @Test
    void companiesCannotSeeEachOthersData() throws Exception {
        String a = signup("Alpha Contracting");
        String b = signup("Beta Builders");
        long projectA = createProject(a, "1000.00");

        mvc.perform(get("/api/projects/" + projectA).header("Authorization", b)).andExpect(status().isNotFound());
        mvc.perform(get("/api/projects/" + projectA + "/expenses").header("Authorization", b))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/projects").header("Authorization", b))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void ownerInvitesTeammateWhoJoinsTheSameCompany() throws Exception {
        String owner = signup("Gamma Group");
        long projectId = createProject(owner, "5000.00");
        String email = "site-" + UUID.randomUUID() + "@example.com";
        JsonNode invite = body(mvc.perform(post("/api/team/invites").header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"SITE_MANAGER\"}"))
                .andExpect(status().isCreated()));
        String token = invite.get("token").asText();

        mvc.perform(get("/api/invites/preview").param("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Gamma Group"));
        JsonNode joined = body(mvc.perform(post("/api/invites/accept").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"fullName\":\"Mona\",\"password\":\"site-password-1\"}"))
                .andExpect(status().isCreated()));
        String manager = "Bearer " + joined.get("token").asText();

        submit(manager, projectId, "100.00", null);
        mvc.perform(post("/api/invites/accept").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"fullName\":\"Again\",\"password\":\"site-password-1\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/team/invites").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@example.com\",\"role\":\"FINANCE\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void approvedExpenseCountsAgainstBudgetAndOwnersCannotReviewTheirOwn() throws Exception {
        String manager = login("manager@sitespend.dev", "demo1234");
        String finance = login("finance@sitespend.dev", "demo1234");
        long projectId = createProject(finance, "1000.00");
        long expenseId = submit(manager, projectId, "400.00", null);

        mvc.perform(post("/api/expenses/" + expenseId + "/approve").header("Authorization", manager))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/expenses/" + expenseId + "/approve").header("Authorization", finance))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedBy").value("Sara Nabil"));
        mvc.perform(get("/api/projects/" + projectId).header("Authorization", finance))
                .andExpect(jsonPath("$.approved").value(400.0))
                .andExpect(jsonPath("$.remaining").value(600.0));

        String owner = signup("Delta Co");
        long ownProject = createProject(owner, "1000.00");
        long ownExpense = submit(owner, ownProject, "50.00", null);
        mvc.perform(post("/api/expenses/" + ownExpense + "/approve").header("Authorization", owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You can't review an expense you submitted"));
    }

    @Test
    void blocksApprovalThatWouldExceedBudget() throws Exception {
        String manager = login("manager@sitespend.dev", "demo1234");
        String finance = login("finance@sitespend.dev", "demo1234");
        long projectId = createProject(finance, "500.00");
        long first = submit(manager, projectId, "300.00", "2026-01-10");
        long second = submit(manager, projectId, "250.00", "2026-03-10");

        mvc.perform(post("/api/expenses/" + first + "/approve").header("Authorization", finance))
                .andExpect(status().isOk());
        mvc.perform(post("/api/expenses/" + second + "/approve").header("Authorization", finance))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Approving this expense would exceed the project budget by 50.00"));
    }

    @Test
    void flagsLikelyDuplicates() throws Exception {
        String manager = login("manager@sitespend.dev", "demo1234");
        String finance = login("finance@sitespend.dev", "demo1234");
        long projectId = createProject(finance, "5000.00");
        submit(manager, projectId, "777.00", "2026-02-01");
        long dup = submit(manager, projectId, "777.00", "2026-02-03");

        JsonNode list = body(mvc.perform(get("/api/projects/" + projectId + "/expenses").header("Authorization", finance)));
        JsonNode flagged = null;
        for (JsonNode e : list) {
            if (e.get("id").asLong() == dup) {
                flagged = e;
            }
        }
        assertEquals("high", flagged.get("aiFlagLevel").asText());
        assertTrue(flagged.get("aiFlagReason").asText().startsWith("Possible duplicate"));
    }

    @Test
    void receiptUploadIsValidatedStoredAndReadByAi() throws Exception {
        String manager = login("manager@sitespend.dev", "demo1234");
        byte[] png = new byte[64];
        png[0] = (byte) 0x89;
        png[1] = 'P';
        png[2] = 'N';
        png[3] = 'G';
        JsonNode res = body(mvc.perform(multipart("/api/receipts")
                        .file(new MockMultipartFile("file", "r.png", "image/png", png))
                        .header("Authorization", manager))
                .andExpect(status().isCreated()));
        assertTrue(res.get("receiptKey").asText().matches("\\d+/[0-9a-f-]+\\.png"));
        assertEquals("Ezz Steel", res.get("extracted").get("vendor").asText());
        assertEquals(12400.5, res.get("extracted").get("amount").asDouble());
        assertEquals("MATERIALS", res.get("extracted").get("category").asText());
        assertTrue(res.get("extracted").get("date").isNull(), "future dates from the model are dropped");

        mvc.perform(multipart("/api/receipts")
                        .file(new MockMultipartFile("file", "evil.png", "image/png", "<script>alert(1)</script>".getBytes()))
                        .header("Authorization", manager))
                .andExpect(status().isConflict());
    }

    @Test
    void askAnswersFromCompanyData() throws Exception {
        String finance = login("finance@sitespend.dev", "demo1234");
        mvc.perform(post("/api/ai/ask").header("Authorization", finance).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What did we spend on rebar?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Stub answer from your data."));
        mvc.perform(get("/api/ai/status").header("Authorization", finance))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthCapUsd").value(20));
    }

    @Test
    void peopleCanDeleteTheirAccountButNotTheSharedDemoOnes() throws Exception {
        String email = "leaver-" + UUID.randomUUID() + "@example.com";
        JsonNode res = body(mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\"Leaving Co\",\"fullName\":\"Leaver\",\"email\":\"" + email
                                + "\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isCreated()));
        String token = "Bearer " + res.get("token").asText();

        mvc.perform(delete("/api/auth/account").header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isUnauthorized());

        String demo = login("manager@sitespend.dev", "demo1234");
        mvc.perform(delete("/api/auth/account").header("Authorization", demo)).andExpect(status().isConflict());
    }

    @Test
    void validatesExpenseInput() throws Exception {
        String manager = login("manager@sitespend.dev", "demo1234");
        String finance = login("finance@sitespend.dev", "demo1234");
        long projectId = createProject(finance, "1000.00");

        JsonNode error = body(mvc.perform(post("/api/projects/" + projectId + "/expenses")
                        .header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"\",\"category\":\"MATERIALS\",\"amount\":-5}"))
                .andExpect(status().isBadRequest()));
        assertTrue(error.get("fieldErrors").has("amount"));
        assertTrue(error.get("fieldErrors").has("description"));
    }
}
