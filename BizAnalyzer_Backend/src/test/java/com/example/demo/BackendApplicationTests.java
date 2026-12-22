package com.example.demo;

import com.example.demo.config.DataInitializer;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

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

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private DataInitializer initializer;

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

    @Test
    void adminPasswordSettingRecoversALostPassword() throws Exception {
        User admin = users.findByUsername("admin").orElseThrow();
        admin.setPassword(encoder.encode("some-forgotten-password"));
        admin.setIsActive(false);
        users.save(admin);
        initializer.run();
        login("admin", "test-admin-pass");
    }

    @Test
    void analyticsMatchTheSalesList() throws Exception {
        String token = login("staff", "test-staff-pass");
        String analytics = getJson("/api/analytics?year=2025", token);
        String sales = getJson("/api/sales?year=2025&size=1000", token);
        assertEquals((int) JsonPath.read(sales, "$.totalElements"), (int) JsonPath.read(analytics, "$.totals.orders"));
        List<Number> amounts = JsonPath.read(sales, "$.content[*].totalAmount");
        assertEquals(amounts.stream().mapToDouble(Number::doubleValue).sum(),
            ((Number) JsonPath.read(analytics, "$.totals.revenue")).doubleValue(), 0.5);
        assertEquals(12, (int) JsonPath.read(analytics, "$.monthly.length()"));
        getJson("/api/analytics?year=2025&month=3", token);
    }

    @Test
    void salesCanBeSearchedAndFiltered() throws Exception {
        String token = login("staff", "test-staff-pass");
        String found = getJson("/api/sales?search=catalog-2025-00001", token);
        assertEquals(1, (int) JsonPath.read(found, "$.totalElements"));
        String upi = getJson("/api/sales?payment=UPI&sortBy=amount&sortDir=asc", token);
        assertEquals("UPI", JsonPath.read(upi, "$.content[0].paymentMethod"));
    }

    @Test
    void newSaleUpdatesAnalyticsAndDeletingReturnsStock() throws Exception {
        String admin = login("admin", "test-admin-pass");
        String products = getJson("/api/products?sortBy=stockQuantity&size=1", admin);
        int productId = JsonPath.read(products, "$.content[0].id");
        int stock = JsonPath.read(products, "$.content[0].stockQuantity");
        int before = JsonPath.read(getJson("/api/analytics", admin), "$.today.orders");

        String sale = mvc.perform(post("/api/sales").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[{\"productId\":" + productId + ",\"quantity\":2}]}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertEquals(before + 1, (int) JsonPath.read(getJson("/api/analytics", admin), "$.today.orders"));
        assertEquals(stock - 2, (int) JsonPath.read(getJson("/api/products/" + productId, admin), "$.stockQuantity"));

        int saleId = JsonPath.read(sale, "$.id");
        mvc.perform(delete("/api/sales/" + saleId + "?restoreStock=true").header("Authorization", admin))
            .andExpect(status().isOk());
        assertEquals(before, (int) JsonPath.read(getJson("/api/analytics", admin), "$.today.orders"));
        assertEquals(stock, (int) JsonPath.read(getJson("/api/products/" + productId, admin), "$.stockQuantity"));
        mvc.perform(delete("/api/sales/" + saleId).header("Authorization", admin))
            .andExpect(status().isNotFound());
        getJson("/api/products/units-sold", admin);
    }

    @Test
    void onlyAdminsManageTheTeam() throws Exception {
        String body = "{\"username\":\"ravi\",\"email\":\"ravi@example.com\",\"password\":\"long-enough\",\"role\":\"STAFF\"}";
        mvc.perform(post("/api/admin/users").header("Authorization", login("staff", "test-staff-pass"))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        String admin = login("admin", "test-admin-pass");
        String created = mvc.perform(post("/api/admin/users").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String ravi = login("ravi", "long-enough");
        mvc.perform(patch("/api/admin/users/" + JsonPath.read(created, "$.id") + "/active?value=false")
                .header("Authorization", admin))
            .andExpect(status().isOk());
        mvc.perform(get("/api/sales").header("Authorization", ravi)).andExpect(status().isUnauthorized());
    }

    @Test
    void publicRegistrationIsClosed() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
    }

    private String getJson(String url, String token) throws Exception {
        return mvc.perform(get(url).header("Authorization", token))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
