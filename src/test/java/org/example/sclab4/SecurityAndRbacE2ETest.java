package org.example.sclab4;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SecurityAndRbacE2ETest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error", is("unauthorized")));
    }

    @Test
    void rbacEnforcesUserAuditorAndAdminRolesEndToEnd() throws Exception {
        long user1Id = registerUser("alice", "Alice", "AlicePass123!");
        long user2Id = registerUser("bob", "Bob", "BobPass123!");

        String aliceToken = login("alice", "AlicePass123!");
        String bobToken = login("bob", "BobPass123!");
        String auditorToken = login("auditor", "AuditorPass123!");
        String adminToken = login("admin", "AdminPass123!");

        // Regular user cannot create global category -> 403 forbidden
        mockMvc.perform(post("/category/global")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Global\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", is("forbidden")));

        // Admin creates global category -> 201
        MvcResult globalCatRes = mockMvc.perform(post("/category/global")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Food\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long globalCategoryId = readId(globalCatRes);

        // User creates personal account, tops up, creates expense
        MvcResult accRes = mockMvc.perform(post("/account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balance\":100.00}"))
                .andExpect(status().isCreated())
                .andReturn();
        long accountId = readId(accRes);

        mockMvc.perform(post("/account/" + accountId + "/topup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance", is(150.00)));

        MvcResult recRes = mockMvc.perform(post("/record")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category_id\":" + globalCategoryId + ",\"amount\":30.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remaining_balance", is(120.00)))
                .andReturn();
        long recordId = readId(recRes);

        // Cross-user isolation: Bob gets 404 on Alice's user/record/account
        mockMvc.perform(get("/user/" + user1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/record/" + recordId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        // Auditor has read-only access across users, 403 on mutations
        mockMvc.perform(get("/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/record")
                        .param("user_id", String.valueOf(user1Id))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/record")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"user_id\":" + user1Id
                                + ",\"category_id\":" + globalCategoryId
                                + ",\"amount\":10.00}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", is("forbidden")));

        // Admin can promote role and delete user
        mockMvc.perform(patch("/user/" + user2Id + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"auditor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("auditor")));

        mockMvc.perform(delete("/user/" + user2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private long registerUser(String username, String name, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username
                                + "\",\"name\":\"" + name
                                + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("user")))
                .andReturn();
        return readId(result);
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("access_token").asText();
    }

    private long readId(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}
