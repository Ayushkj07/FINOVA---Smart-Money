package com.finova;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.entity.Role;
import com.finova.entity.User;
import com.finova.entity.enums.RoleType;
import com.finova.repository.*;
import com.finova.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@org.springframework.transaction.annotation.Transactional
class ModulePersistenceSuiteTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Authentication userAAuth;
    private Authentication userBAuth;

    @BeforeEach
    void setupUsers() {
        Role studentRole = roleRepository.findByName(RoleType.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_STUDENT).description("Student").build()));

        String suffix = String.valueOf(System.nanoTime());
        User userA = User.builder()
                .email("persist-a-" + suffix + "@finova.com")
                .fullName("Persist User A")
                .password(passwordEncoder.encode("Test@1234"))
                .isActive(true)
                .isVerified(true)
                .roles(Set.of(studentRole))
                .build();
        userA.setEmailVerified(true);
        userA.setAccountStatus("ACTIVE");
        userA = userRepository.save(userA);

        User userB = User.builder()
                .email("persist-b-" + suffix + "@finova.com")
                .fullName("Persist User B")
                .password(passwordEncoder.encode("Test@1234"))
                .isActive(true)
                .isVerified(true)
                .roles(Set.of(studentRole))
                .build();
        userB.setEmailVerified(true);
        userB.setAccountStatus("ACTIVE");
        userB = userRepository.save(userB);

        UserPrincipal pa = UserPrincipal.create(userA);
        UserPrincipal pb = UserPrincipal.create(userB);
        userAAuth = new UsernamePasswordAuthenticationToken(pa, null, pa.getAuthorities());
        userBAuth = new UsernamePasswordAuthenticationToken(pb, null, pb.getAuthorities());
    }

    @Test
    void allSevenModulesSupportFullCrudSyncAndUserIsolation() throws Exception {
        String today = LocalDate.now().toString();
        LocalDate now = LocalDate.now();

        // 1. INCOME CRUD + Isolation
        MvcResult incCreate = mockMvc.perform(post("/api/incomes").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Internship Stipend\",\"amount\":15000,\"categoryName\":\"Internship Stipend\",\"incomeDate\":\"" + today + "\",\"paymentMethod\":\"BANK_TRANSFER\",\"isRecurring\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long incomeId = objectMapper.readTree(incCreate.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/incomes/" + incomeId).with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated Stipend\",\"amount\":18000,\"category\":\"Internship Stipend\",\"date\":\"" + today + "\",\"paymentMethod\":\"UPI\",\"isRecurring\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/incomes/" + incomeId).with(authentication(userBAuth)))
                .andExpect(status().isForbidden());

        // 2. EXPENSE CRUD + Validation 400 + Budget & Dashboard Sync
        mockMvc.perform(post("/api/expenses").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"amount\":-5}"))
                .andExpect(status().isBadRequest());

        MvcResult expCreate = mockMvc.perform(post("/api/expenses").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Canteen Lunch\",\"amount\":450,\"categoryName\":\"Food\",\"expenseDate\":\"" + today + "\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(expCreate.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/expenses/" + expenseId).with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hostel Dinner\",\"amount\":550,\"categoryName\":\"Food\",\"date\":\"" + today + "\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isOk());

        // 3. SMART BUDGET CRUD + Real Expense Rollup (Food -> Food & Groceries alias matching)
        MvcResult budgetRes = mockMvc.perform(post("/api/budgets").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"month\":" + now.getMonthValue() + ",\"year\":" + now.getYear() + ",\"periodType\":\"MONTHLY\",\"totalBudgetLimit\":12000,\"categories\":[{\"categoryName\":\"Food & Groceries\",\"allocatedAmount\":5000}]}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode budgetJson = objectMapper.readTree(budgetRes.getResponse().getContentAsString());
        long budgetId = budgetJson.get("id").asLong();
        assertTrue(budgetJson.get("totalSpentAmount").asDouble() >= 550.0);
        assertTrue(budgetJson.get("categories").get(0).get("spentAmount").asDouble() >= 550.0);

        // 4. SAVINGS GOALS + CONTRIBUTIONS
        MvcResult goalRes = mockMvc.perform(post("/api/savings").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"goalName\":\"Laptop Fund\",\"targetAmount\":50000,\"currentAmount\":1000,\"targetDate\":\"" + now.plusMonths(3) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long goalId = objectMapper.readTree(goalRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/savings/" + goalId).with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Laptop M3 Fund\",\"targetAmount\":55000,\"currentAmount\":1000,\"targetDate\":\"" + now.plusMonths(4) + "\"}"))
                .andExpect(status().isOk());

        MvcResult contribRes = mockMvc.perform(post("/api/savings/" + goalId + "/contributions").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":2500,\"note\":\"Freelance bonus\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode goalAfterContrib = objectMapper.readTree(contribRes.getResponse().getContentAsString());
        assertEquals(3500.0, goalAfterContrib.get("currentAmount").asDouble(), 0.01);
        assertEquals("Freelance bonus", goalAfterContrib.get("contributions").get(0).get("notes").asText());

        // 5. DEBTS & LOANS + REPAYMENTS
        MvcResult debtRes = mockMvc.perform(post("/api/debts").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"personName\":\"Rohan\",\"debtType\":\"BORROWED\",\"initialAmount\":2000,\"emiAmount\":500,\"dueDate\":\"" + now.plusDays(15) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long debtId = objectMapper.readTree(debtRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult repayRes = mockMvc.perform(post("/api/debts/" + debtId + "/repayments").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":500,\"note\":\"UPI installment 1\",\"repaymentDate\":\"" + today + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode debtAfterRepay = objectMapper.readTree(repayRes.getResponse().getContentAsString());
        assertEquals(1500.0, debtAfterRepay.get("outstandingBalance").asDouble(), 0.01);

        // 6. SUBSCRIPTIONS CRUD + Toggle + Dashboard Sync
        MvcResult subRes = mockMvc.perform(post("/api/subscriptions").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Spotify Student\",\"amount\":59,\"billingCycle\":\"MONTHLY\",\"startDate\":\"" + today + "\",\"nextBillingDate\":\"" + now.plusDays(20) + "\",\"remindBeforeDays\":3}"))
                .andExpect(status().isCreated())
                .andReturn();
        long subId = objectMapper.readTree(subRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult dashRes = mockMvc.perform(get("/api/dashboard/summary").with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dash = objectMapper.readTree(dashRes.getResponse().getContentAsString());
        assertTrue(dash.get("monthlyIncome").asDouble() >= 18000.0);
        assertTrue(dash.get("monthlyExpenses").asDouble() >= 550.0);
        assertTrue(dash.get("totalSavings").asDouble() >= 3500.0);
        assertTrue(dash.get("outstandingDebt").asDouble() >= 1500.0);
        assertTrue(dash.get("monthlySubscriptionsSpend").asDouble() >= 59.0);

        mockMvc.perform(patch("/api/subscriptions/" + subId + "/toggle").with(authentication(userAAuth)))
                .andExpect(status().isOk());

        // 7A. SPLITS CREATE + MARK PAID + SETTLE + DELETE
        MvcResult splitRes = mockMvc.perform(post("/api/features/splits").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hostel WiFi\",\"totalAmount\":1200,\"splitType\":\"EQUAL\",\"members\":[{\"memberName\":\"Me\"},{\"memberName\":\"Amit\"}]}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode splitJson = objectMapper.readTree(splitRes.getResponse().getContentAsString());
        long splitId = splitJson.get("id").asLong();
        long memberId = splitJson.get("members").get(0).get("id").asLong();

        mockMvc.perform(patch("/api/features/splits/" + splitId + "/members/" + memberId + "/paid").with(authentication(userAAuth)))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/features/splits/" + splitId + "/settle").with(authentication(userAAuth)))
                .andExpect(status().isOk());

        // 7B. JOURNAL CREATE + UPDATE + DELETE
        MvcResult jRes = mockMvc.perform(post("/api/features/journal").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Cooked Dinner\",\"entryDate\":\"" + today + "\",\"reflectionText\":\"Saved Rs 300 today\",\"sentiment\":\"PROUD\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long journalId = objectMapper.readTree(jRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/features/journal/" + journalId).with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Cooked Dinner Edited\",\"entryDate\":\"" + today + "\",\"notes\":\"Updated reflection note\",\"sentiment\":\"MOTIVATED\"}"))
                .andExpect(status().isOk());

        // 7C. CHALLENGES CREATE + PROGRESS
        MvcResult chRes = mockMvc.perform(post("/api/features/challenges").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"10-Day Homemade Lunch\",\"description\":\"Bring lunch from hostel\",\"targetSavings\":1000,\"durationDays\":10}"))
                .andExpect(status().isCreated())
                .andReturn();
        long participantId = objectMapper.readTree(chRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult progRes = mockMvc.perform(post("/api/features/challenges/participants/" + participantId + "/progress?amount=1000").with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals("COMPLETED", objectMapper.readTree(progRes.getResponse().getContentAsString()).get("status").asText());

        // Cross-user isolation checks (User B cannot mutate or delete any User A records)
        mockMvc.perform(delete("/api/incomes/" + incomeId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/expenses/" + expenseId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/budgets/" + budgetId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/savings/" + goalId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/debts/" + debtId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/subscriptions/" + subId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/features/splits/" + splitId).with(authentication(userBAuth))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/features/journal/" + journalId).with(authentication(userBAuth))).andExpect(status().isForbidden());

        // Clean DELETE across all modules by User A
        mockMvc.perform(delete("/api/incomes/" + incomeId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/expenses/" + expenseId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/budgets/" + budgetId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/savings/" + goalId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/debts/" + debtId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/subscriptions/" + subId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/features/splits/" + splitId).with(authentication(userAAuth))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/features/journal/" + journalId).with(authentication(userAAuth))).andExpect(status().isNoContent());
    }
}
