package com.hemanth.banking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests through the real HTTP layer, security filter and H2 database.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BankingApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ---------- helpers ----------

    private String registerAndGetToken(String name) throws Exception {
        String email = name.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", name, "email", email, "password", "secret123"))))
                .andExpect(status().isCreated())
                .andReturn();
        return read(result).get("token").asText();
    }

    private String openAccount(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts").header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        return read(result).get("accountNumber").asText();
    }

    private void deposit(String token, String account, String amount) throws Exception {
        mockMvc.perform(post("/api/accounts/" + account + "/deposit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("amount", amount))))
                .andExpect(status().isOk());
    }

    private String balance(String token, String account) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/accounts/" + account).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return read(result).get("balance").asText();
    }

    private String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    // ---------- tests ----------

    @Test
    void fullBankingFlow_registerDepositTransferAndStatement() throws Exception {
        String raviToken = registerAndGetToken("Ravi");
        String priyaToken = registerAndGetToken("Priya");
        String raviAccount = openAccount(raviToken);
        String priyaAccount = openAccount(priyaToken);

        deposit(raviToken, raviAccount, "5000.00");

        mockMvc.perform(post("/api/transfers")
                        .header("Authorization", "Bearer " + raviToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fromAccount", raviAccount, "toAccount", priyaAccount,
                                "amount", "1200.50", "description", "Dinner split"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TRANSFER"));

        assertThat(new java.math.BigDecimal(balance(raviToken, raviAccount))).isEqualByComparingTo("3799.50");
        assertThat(new java.math.BigDecimal(balance(priyaToken, priyaAccount))).isEqualByComparingTo("1200.50");

        // Statement shows newest first: the transfer, then the deposit
        mockMvc.perform(get("/api/accounts/" + raviAccount + "/transactions")
                        .header("Authorization", "Bearer " + raviToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$.content[1].type").value("DEPOSIT"));
    }

    @Test
    void failedTransferRollsBackAndBalanceIsUnchanged() throws Exception {
        String token = registerAndGetToken("Arun");
        String account = openAccount(token);
        deposit(token, account, "1000");

        // Target account does not exist -> 404, and nothing must have been debited
        mockMvc.perform(post("/api/transfers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fromAccount", account, "toAccount", "HB0000000000", "amount", "500"))))
                .andExpect(status().isNotFound());

        assertThat(new java.math.BigDecimal(balance(token, account))).isEqualByComparingTo("1000");
    }

    @Test
    void insufficientBalanceGives422() throws Exception {
        String token = registerAndGetToken("Meena");
        String account = openAccount(token);

        mockMvc.perform(post("/api/accounts/" + account + "/withdraw")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("amount", "100"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Insufficient balance in account " + account));
    }

    @Test
    void requestWithoutTokenGives401() throws Exception {
        mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithForgedTokenGives401() throws Exception {
        mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotSeeAnotherCustomersAccount() throws Exception {
        String ownerToken = registerAndGetToken("Kumar");
        String intruderToken = registerAndGetToken("Intruder");
        String account = openAccount(ownerToken);

        mockMvc.perform(get("/api/accounts/" + account).header("Authorization", "Bearer " + intruderToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotReachAdminEndpoints() throws Exception {
        String token = registerAndGetToken("Selvi");
        mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanReadAuditTrailIncludingFailedAttempts() throws Exception {
        String token = registerAndGetToken("Gopal");
        String account = openAccount(token);
        // A failed withdrawal must still be in the audit log (REQUIRES_NEW transaction)
        mockMvc.perform(post("/api/accounts/" + account + "/withdraw")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("amount", "50"))))
                .andExpect(status().isUnprocessableEntity());

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "admin@bank.com", "password", "admin123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        String adminToken = read(login).get("token").asText();

        MvcResult logs = mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        boolean failedWithdrawLogged = false;
        for (JsonNode entry : read(logs)) {
            if ("WITHDRAW".equals(entry.get("action").asText()) && !entry.get("success").asBoolean()
                    && entry.get("details").asText().contains(account)) {
                failedWithdrawLogged = true;
            }
        }
        assertThat(failedWithdrawLogged).isTrue();
    }

    @Test
    void invalidInputGives400WithFieldMessage() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "X", "email", "not-an-email", "password", "123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void wrongPasswordGives401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "admin@bank.com", "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());
    }
}
