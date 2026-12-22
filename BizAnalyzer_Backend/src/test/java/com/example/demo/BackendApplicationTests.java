package com.example.demo;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BackendApplicationTests {

    @Autowired
    private MockMvc mvc;

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    @Test
    void anonymousRequestsGet401() throws Exception {
        mvc.perform(get("/api/sales")).andExpect(status().isUnauthorized());
    }

    @Test
    void oldDefaultPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void salesNeverExposePasswordHashes() throws Exception {
        mvc.perform(get("/api/sales").header("Authorization", login("staff", "test-staff-pass")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].createdBy.username").value("admin"))
            .andExpect(content().string(not(containsString("\"password\""))));
    }

    @Test
    void staffCannotDeleteSales() throws Exception {
        mvc.perform(delete("/api/sales/1").header("Authorization", login("staff", "test-staff-pass")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
    }

    @Test
    void negativeQuantitiesAreRejected() throws Exception {
        mvc.perform(post("/api/sales").header("Authorization", login("staff", "test-staff-pass"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[{\"productId\":1,\"quantity\":-5}]}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void productsNeedAName() throws Exception {
        mvc.perform(post("/api/products").header("Authorization", login("staff", "test-staff-pass"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"costPrice\":10,\"sellingPrice\":20,\"stockQuantity\":1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void readAlertsAreNotRecreated() throws Exception {
        String token = login("staff", "test-staff-pass");
        String first = mvc.perform(get("/api/alerts").header("Authorization", token))
            .andReturn().getResponse().getContentAsString();
        mvc.perform(put("/api/alerts/mark-all-read").header("Authorization", token))
            .andExpect(status().isOk());
        String second = mvc.perform(get("/api/alerts").header("Authorization", token))
            .andReturn().getResponse().getContentAsString();
        assertEquals((int) JsonPath.read(first, "$.length()"), (int) JsonPath.read(second, "$.length()"));
        mvc.perform(get("/api/alerts/unread-count").header("Authorization", token))
            .andExpect(content().string("0"));
    }
}
