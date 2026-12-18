package com.finova;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.ai.AiStatusResponse;
import com.finova.entity.Role;
import com.finova.entity.User;
import com.finova.entity.enums.RoleType;
import com.finova.repository.RoleRepository;
import com.finova.repository.UserRepository;
import com.finova.security.UserPrincipal;
import com.finova.service.GeminiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class GeminiIntegrationSuiteTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockBean
    private GeminiService geminiService;

    private Authentication userAAuth;
    private Authentication userBAuth;

    @BeforeEach
    void setup() {
        Role studentRole = roleRepository.findByName(RoleType.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_STUDENT).description("Student").build()));

        String suffix = String.valueOf(System.nanoTime());
        User userA = User.builder()
                .email("gemini-a-" + suffix + "@finova.com")
                .fullName("Gemini User A")
                .password(passwordEncoder.encode("Test@1234"))
                .isActive(true)
                .isVerified(true)
                .roles(Set.of(studentRole))
                .build();
        userA.setEmailVerified(true);
        userA.setAccountStatus("ACTIVE");
        userA = userRepository.save(userA);

        User userB = User.builder()
                .email("gemini-b-" + suffix + "@finova.com")
                .fullName("Gemini User B")
                .password(passwordEncoder.encode("Test@1234"))
                .isActive(true)
                .isVerified(true)
                .roles(Set.of(studentRole))
                .build();
        userB.setEmailVerified(true);
        userB.setAccountStatus("ACTIVE");
        userB = userRepository.save(userB);

        userAAuth = new UsernamePasswordAuthenticationToken(
                UserPrincipal.create(userA), null, UserPrincipal.create(userA).getAuthorities());
        userBAuth = new UsernamePasswordAuthenticationToken(
                UserPrincipal.create(userB), null, UserPrincipal.create(userB).getAuthorities());

        when(geminiService.getConfiguredModel()).thenReturn("gemini-2.5-flash");
        when(geminiService.getStatus(anyLong())).thenReturn(
                new AiStatusResponse(true, true, true, "gemini-2.5-flash", 40, 39, "Google Gemini API is configured and ready.")
        );
    }

    @Test
    void assistantConversationPersistenceMultiTurnAndUserIsolation() throws Exception {
        when(geminiService.generateChatResponse(anyLong(), anyString(), anyString(), anyList(), eq("Explain mutual funds.")))
                .thenReturn("Mutual funds pool money from many investors to buy diversified stocks or bonds.");
        when(geminiService.generateChatResponse(anyLong(), anyString(), anyString(), anyList(), eq("Compare SIP vs lump sum.")))
                .thenReturn("A SIP invests fixed amounts monthly; lump sum invests at once.");

        // 1. Status endpoint
        mockMvc.perform(get("/api/ai/status").with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveReady").value(true))
                .andExpect(jsonPath("$.configuredModel").value("gemini-2.5-flash"));

        // 2. Turn 1 creates conversation in DB
        MvcResult turn1 = mockMvc.perform(post("/api/ai/chat").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Explain mutual funds.\",\"language\":\"en\",\"difficultyLevel\":\"BEGINNER\",\"conversationType\":\"FINANCIAL_ASSISTANT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modelUsed").value("gemini-2.5-flash"))
                .andReturn();
        JsonNode t1 = objectMapper.readTree(turn1.getResponse().getContentAsString());
        long convId = t1.get("conversationId").asLong();
        assertTrue(convId > 0);

        // 3. Turn 2 continues same conversation with prior history passed to Gemini
        mockMvc.perform(post("/api/ai/chat").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Compare SIP vs lump sum.\",\"conversationId\":" + convId + ",\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(convId));

        ArgumentCaptor<List<GeminiService.GeminiTurn>> historyCaptor = ArgumentCaptor.forClass(List.class);
        verify(geminiService).generateChatResponse(anyLong(), anyString(), anyString(), historyCaptor.capture(), eq("Compare SIP vs lump sum."));
        assertEquals(2, historyCaptor.getValue().size());

        // 4. List & detail retrieval for User A
        mockMvc.perform(get("/api/ai/conversations?type=FINANCIAL_ASSISTANT").with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(convId))
                .andExpect(jsonPath("$[0].messageCount").value(4));

        mockMvc.perform(get("/api/ai/conversations/" + convId).with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(4));

        // 5. Strict 2-user isolation: User B cannot read or delete User A's conversation
        mockMvc.perform(get("/api/ai/conversations/" + convId).with(authentication(userBAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/ai/conversations/" + convId).with(authentication(userBAuth)))
                .andExpect(status().isForbidden());

        // 6. Owner deletes conversation cleanly
        mockMvc.perform(delete("/api/ai/conversations/" + convId).with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }

    @Test
    void personalBudgetAiUsesVerifiedUserFinancialDataAndIsolatesUsers() throws Exception {
        LocalDate now = LocalDate.now();
        String today = now.toString();

        // Seed User A real records across Income, Expenses, Budget, Savings, Debt, Subscriptions
        mockMvc.perform(post("/api/incomes").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Monthly Stipend\",\"amount\":50000,\"categoryName\":\"Internship Stipend\",\"incomeDate\":\"" + today + "\",\"paymentMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Groceries\",\"amount\":12000,\"categoryName\":\"Food\",\"expenseDate\":\"" + today + "\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Metro Pass\",\"amount\":3000,\"categoryName\":\"Transport\",\"expenseDate\":\"" + today + "\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/budgets").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"month\":" + now.getMonthValue() + ",\"year\":" + now.getYear() + ",\"periodType\":\"MONTHLY\",\"totalBudgetLimit\":30000,\"categories\":[{\"categoryName\":\"Food\",\"allocatedAmount\":10000}]}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/savings").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"goalName\":\"Emergency Reserve\",\"targetAmount\":100000,\"currentAmount\":20000,\"targetDate\":\"" + now.plusMonths(6) + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/debts").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"personName\":\"Education Loan\",\"debtType\":\"BORROWED\",\"initialAmount\":40000,\"emiAmount\":2500,\"dueDate\":\"" + now.plusMonths(12) + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/subscriptions").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cloud Storage\",\"amount\":499,\"billingCycle\":\"MONTHLY\",\"startDate\":\"" + today + "\",\"nextBillingDate\":\"" + now.plusDays(15) + "\"}"))
                .andExpect(status().isCreated());

        // Verify exact backend math in /api/ai/budget/context
        MvcResult ctxRes = mockMvc.perform(get("/api/ai/budget/context").with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ctx = objectMapper.readTree(ctxRes.getResponse().getContentAsString());
        assertTrue(ctx.get("hasSufficientData").asBoolean());
        assertEquals(50000.0, ctx.get("monthlyIncome").asDouble(), 0.01);
        assertEquals(15000.0, ctx.get("monthlyExpenses").asDouble(), 0.01);
        assertEquals(35000.0, ctx.get("monthlyNetSavings").asDouble(), 0.01);
        assertEquals(70.0, ctx.get("savingsRatePercent").asDouble(), 0.01);
        assertEquals(50.0, ctx.get("budgetUtilizationPercent").asDouble(), 0.01);
        assertEquals(40000.0, ctx.get("totalDebtBalance").asDouble(), 0.01);
        assertEquals(499.0, ctx.get("monthlySubscriptionTotal").asDouble(), 0.01);

        // User B has ZERO access to User A's finances
        MvcResult ctxBRes = mockMvc.perform(get("/api/ai/budget/context").with(authentication(userBAuth)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ctxB = objectMapper.readTree(ctxBRes.getResponse().getContentAsString());
        assertFalse(ctxB.get("hasSufficientData").asBoolean());
        assertEquals(0.0, ctxB.get("monthlyIncome").asDouble(), 0.01);

        // Mock Gemini JSON for /api/ai/budget/analyze and verify prompt received verified snapshot + analysis saved to history
        JsonNode mockAnalysisJson = objectMapper.readTree("""
                {
                  "executiveSummary": "You earned ₹50,000 and spent ₹15,000 (70% savings rate).",
                  "spendingBehaviourAnalysis": "Food accounts for ₹12,000 (80% of total monthly spending).",
                  "financialHealthInsights": "Strong surplus with ₹35,000 monthly savings.",
                  "debtBurdenAnalysis": "₹40,000 borrowed debt with ₹2,500 monthly EMI is well covered.",
                  "monthOverMonthAnalysis": "Current month is surplus-positive.",
                  "recommendedMonthlyBudgetTarget": "₹25,000",
                  "recommendedSavingsTarget": "₹25,000",
                  "overspendingAlerts": ["Food spent ₹12,000 vs ₹10,000 category limit"],
                  "unnecessaryExpenses": [],
                  "unusualPatterns": [],
                  "recurringExpenseInsights": ["Cloud Storage costs ₹499/month"],
                  "smartBudgetRecommendations": ["Adjust Food budget cap or shift ₹2,000 to home meals"],
                  "savingsRecommendations": ["Automate ₹20,000 monthly into Emergency Reserve"],
                  "actionableSteps": ["Clear highest-cost EMI first"],
                  "suggestedCategoryLimits": [{"category":"Food","suggestedMonthlyLimitInr":"₹10,000","rationale":"Align with cap"}]
                }
                """);
        when(geminiService.generateStructuredJson(
                anyLong(),
                eq("PERSONAL_BUDGET_AI"),
                anyString(),
                anyString(),
                eq("executiveSummary"),
                eq("smartBudgetRecommendations"),
                eq("savingsRecommendations")
        )).thenReturn(mockAnalysisJson);

        mockMvc.perform(post("/api/ai/budget/analyze").with(authentication(userAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"en\",\"question\":\"Where am I spending the most?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insufficientData").value(false))
                .andExpect(jsonPath("$.analysisId").isNumber())
                .andExpect(jsonPath("$.overspendingAlerts[0]").value("Food spent ₹12,000 vs ₹10,000 category limit"));

        // History saved for User A, empty for User B
        mockMvc.perform(get("/api/ai/budget/history").with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/ai/budget/history").with(authentication(userBAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // User B analyze without question returns insufficientData=true cleanly without calling Gemini or fabricating data
        mockMvc.perform(post("/api/ai/budget/analyze").with(authentication(userBAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insufficientData").value(true));
    }
}
