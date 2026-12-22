package com.finova;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.config.CorsConfig;
import com.finova.controller.ProductionFrontendRedirectController;
import com.finova.dto.intelligence.IntelligenceDtos.OrderRequest;
import com.finova.entity.Role;
import com.finova.entity.User;
import com.finova.entity.enums.RoleType;
import com.finova.repository.*;
import com.finova.security.JwtTokenProvider;
import com.finova.security.UserPrincipal;
import com.finova.service.VirtualTradingService;
import com.finova.service.impl.MarketDataProviderImpl;
import com.finova.service.impl.VirtualTradingServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class SecurityAndPersistenceAuditTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    @Autowired private VirtualPortfolioRepository portfolioRepository;
    @Autowired private VirtualHoldingRepository holdingRepository;
    @Autowired private VirtualTransactionRepository transactionRepository;
    @Autowired private VirtualOrderRepository orderRepository;
    @Autowired private WatchlistItemRepository watchlistRepository;

    private User studentA;
    private User studentB;
    private User adminUser;
    private Authentication studentAAuth;
    private Authentication studentBAuth;
    private Authentication adminAuth;
    private String studentAJwt;

    @BeforeEach
    void setup() {
        Role studentRole = roleRepository.findByName(RoleType.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_STUDENT).description("Student").build()));
        Role adminRole = roleRepository.findByName(RoleType.ROLE_ADMIN)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_ADMIN).description("Admin").build()));

        String suffix = String.valueOf(System.nanoTime());

        studentA = User.builder()
                .email("audit-a-" + suffix + "@finova.edu")
                .fullName("Audit Student A")
                .password(passwordEncoder.encode("StrongPass@123"))
                .isActive(true)
                .isVerified(true)
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
        studentA.setEmailVerified(true);
        studentA.setAccountStatus("ACTIVE");
        studentA = userRepository.save(studentA);

        studentB = User.builder()
                .email("audit-b-" + suffix + "@finova.edu")
                .fullName("Audit Student B")
                .password(passwordEncoder.encode("StrongPass@123"))
                .isActive(true)
                .isVerified(true)
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
        studentB.setEmailVerified(true);
        studentB.setAccountStatus("ACTIVE");
        studentB = userRepository.save(studentB);

        adminUser = User.builder()
                .email("audit-admin-" + suffix + "@finova.edu")
                .fullName("Audit Admin")
                .password(passwordEncoder.encode("AdminPass@123"))
                .isActive(true)
                .isVerified(true)
                .roles(new HashSet<>(Set.of(adminRole)))
                .build();
        adminUser.setEmailVerified(true);
        adminUser.setAccountStatus("ACTIVE");
        adminUser = userRepository.save(adminUser);

        UserPrincipal pa = UserPrincipal.create(studentA);
        UserPrincipal pb = UserPrincipal.create(studentB);
        UserPrincipal padm = UserPrincipal.create(adminUser);
        studentAAuth = new UsernamePasswordAuthenticationToken(pa, null, pa.getAuthorities());
        studentBAuth = new UsernamePasswordAuthenticationToken(pb, null, pb.getAuthorities());
        adminAuth = new UsernamePasswordAuthenticationToken(padm, null, padm.getAuthorities());
        studentAJwt = jwtTokenProvider.generateToken(studentAAuth);
    }

    @Test
    @DisplayName("CORS rejects wildcards and unapproved origins while permitting Vercel production origin")
    void corsRejectsWildcardAndUnapprovedOrigins() throws Exception {
        // Live MockMvc preflight test
        mockMvc.perform(options("/api/dashboard/summary")
                        .header("Origin", "https://evil-attacker.vercel.app")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        mockMvc.perform(options("/api/dashboard/summary")
                        .header("Origin", "https://finova-smart-money.vercel.app")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://finova-smart-money.vercel.app"));

        // Unit check on CorsConfig under simulated 'prod' profile with wildcard attempt in env
        MockEnvironment prodEnv = new MockEnvironment().withProperty("spring.profiles.active", "prod");
        prodEnv.setActiveProfiles("prod");
        CorsConfig prodCors = new CorsConfig(prodEnv);
        ReflectionTestUtils.setField(
                prodCors,
                "allowedOrigins",
                "*,https://*.vercel.app,https://finova-smart-money.vercel.app,http://localhost:5173"
        );
        CorsConfigurationSource source = prodCors.corsConfigurationSource();
        CorsConfiguration cfg = source.getCorsConfiguration(new org.springframework.mock.web.MockHttpServletRequest("GET", "/api/incomes"));
        assertNotNull(cfg);
        List<String> origins = cfg.getAllowedOrigins();
        List<String> patterns = cfg.getAllowedOriginPatterns();
        assertNotNull(origins);
        assertFalse(origins.contains("*"), "Wildcard '*' must never be active in CORS");
        assertFalse(origins.stream().anyMatch(p -> p.contains("*")), "Subdomain wildcard must not be allowed in prod CORS");
        assertFalse(origins.stream().anyMatch(p -> p.contains("localhost")), "Localhost origins must be stripped in prod CORS");
        assertTrue(patterns == null || patterns.isEmpty(), "Wildcard origin patterns must remain disabled in prod");
        assertTrue(origins.contains("https://finova-smart-money.vercel.app"));
    }

    @Test
    @DisplayName("Sensitive endpoints, admin controls & query-token JWT restriction enforce least privilege")
    void authorizationAndQueryTokenGuardsEnforced() throws Exception {
        // 1. /api/integrations/google/config requires ROLE_ADMIN (401 anon, 403 student)
        String configBody = "{\"clientId\":\"cid\",\"clientSecret\":\"csec\"}";
        mockMvc.perform(post("/api/integrations/google/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/integrations/google/config").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/integrations/google/config").with(authentication(adminAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configBody))
                .andExpect(status().isOk());

        // 2. Non-AUTH Google service connect requires authenticated user
        mockMvc.perform(get("/api/integrations/google/connect").param("service", "DRIVE"))
                .andExpect(status().isForbidden());

        // 3. Learning link health dashboard restricted to ROLE_ADMIN
        mockMvc.perform(get("/api/learning/link-health").with(authentication(studentAAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/learning/link-health").with(authentication(adminAuth)))
                .andExpect(status().isOk());

        // 4. Query-param ?token= JWT must NOT authenticate normal REST endpoints
        mockMvc.perform(get("/api/incomes").param("token", studentAJwt))
                .andExpect(status().isUnauthorized());

        // 5. /api/auth/me must return 401 Unauthorized (never 500 NPE) when unauthenticated
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + studentAJwt))
                .andExpect(status().isOk());

        // Header Bearer JWT works normally on REST endpoints
        mockMvc.perform(get("/api/incomes").header("Authorization", "Bearer " + studentAJwt))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Production and DB profiles disable ddl-auto=update, H2 console and Swagger docs")
    void productionYamlConfigsDisableUnsafeSettings() {
        YamlPropertiesFactoryBean prodYaml = new YamlPropertiesFactoryBean();
        prodYaml.setResources(new ClassPathResource("application-prod.yml"));
        Properties prodProps = prodYaml.getObject();
        assertNotNull(prodProps);
        assertEquals("false", prodProps.getProperty("spring.h2.console.enabled"));
        String prodDdlAuto = String.valueOf(prodProps.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertFalse(prodDdlAuto.contains("update"));
        assertTrue("none".equals(prodDdlAuto) || "${SPRING_JPA_HIBERNATE_DDL_AUTO:none}".equals(prodDdlAuto));
        assertEquals("false", prodProps.getProperty("springdoc.api-docs.enabled"));
        assertEquals("false", prodProps.getProperty("springdoc.swagger-ui.enabled"));

        YamlPropertiesFactoryBean mysqlYaml = new YamlPropertiesFactoryBean();
        mysqlYaml.setResources(new ClassPathResource("application-mysql.yml"));
        Properties mysqlProps = mysqlYaml.getObject();
        assertNotNull(mysqlProps);
        assertFalse(String.valueOf(mysqlProps.getProperty("spring.jpa.hibernate.ddl-auto")).contains(":update"));

        YamlPropertiesFactoryBean pgYaml = new YamlPropertiesFactoryBean();
        pgYaml.setResources(new ClassPathResource("application-postgres.yml"));
        Properties pgProps = pgYaml.getObject();
        assertNotNull(pgProps);
        assertFalse(String.valueOf(pgProps.getProperty("spring.jpa.hibernate.ddl-auto")).contains(":update"));
    }

    @Test
    @DisplayName("Financial modules & virtual trading orders persist to database across EntityManager clear and isolate users")
    void databasePersistenceAndCrossUserIsolationVerified() throws Exception {
        String today = LocalDate.now().toString();
        LocalDate now = LocalDate.now();

        // Persist Income, Expense, Budget, Savings, Debt, Subscription via REST -> flush + clear L1 cache -> verify read back
        MvcResult incRes = mockMvc.perform(post("/api/incomes").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Research Grant\",\"amount\":25000,\"categoryName\":\"Scholarship\",\"incomeDate\":\"" + today + "\",\"paymentMethod\":\"BANK_TRANSFER\",\"isRecurring\":false}"))
                .andExpect(status().isCreated())
                .andReturn();
        long incomeId = objectMapper.readTree(incRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult expRes = mockMvc.perform(post("/api/expenses").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Books & Lab\",\"amount\":1200,\"categoryName\":\"Education\",\"expenseDate\":\"" + today + "\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult budRes = mockMvc.perform(post("/api/budgets").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"month\":" + now.getMonthValue() + ",\"year\":" + now.getYear() + ",\"periodType\":\"MONTHLY\",\"totalBudgetLimit\":15000,\"categories\":[{\"categoryName\":\"Education\",\"allocatedAmount\":4000}]}"))
                .andExpect(status().isOk())
                .andReturn();
        long budgetId = objectMapper.readTree(budRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult savRes = mockMvc.perform(post("/api/savings").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"goalName\":\"Emergency Reserve\",\"targetAmount\":30000,\"currentAmount\":5000,\"targetDate\":\"" + now.plusMonths(6) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long goalId = objectMapper.readTree(savRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult debtRes = mockMvc.perform(post("/api/debts").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"personName\":\"Tuition Loan\",\"debtType\":\"BORROWED\",\"initialAmount\":10000,\"emiAmount\":1000,\"dueDate\":\"" + now.plusMonths(10) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long debtId = objectMapper.readTree(debtRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult subRes = mockMvc.perform(post("/api/subscriptions").with(authentication(studentAAuth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cloud IDE Pro\",\"amount\":499,\"billingCycle\":\"MONTHLY\",\"startDate\":\"" + today + "\",\"nextBillingDate\":\"" + now.plusDays(15) + "\",\"remindBeforeDays\":3}"))
                .andExpect(status().isCreated())
                .andReturn();
        long subId = objectMapper.readTree(subRes.getResponse().getContentAsString()).get("id").asLong();

        // Execute Virtual Trading order & watchlist save
        RestTemplate tdRt = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(tdRt).ignoreExpectOrder(true).build();
        long freshEpoch = Instant.now().minusSeconds(30).getEpochSecond();
        server.expect(manyTimes(), requestTo(containsString("symbol=RELIANCE")))
                .andRespond(withSuccess("""
                        {
                          "symbol": "RELIANCE",
                          "exchange": "NSE",
                          "currency": "INR",
                          "timestamp": %d,
                          "close": "1400.00",
                          "previous_close": "1380.00",
                          "is_market_open": true
                        }
                        """.formatted(freshEpoch), MediaType.APPLICATION_JSON));
        VirtualTradingService tdTrading = new VirtualTradingServiceImpl(
                portfolioRepository, holdingRepository, transactionRepository, orderRepository,
                watchlistRepository, userRepository, new MarketDataProviderImpl(tdRt, "", "td-audit-key", 60L)
        );
        tdTrading.placeOrder(studentA.getId(), new OrderRequest("NSE:RELIANCE", "BUY", 5, "MARKET", null, null, null));
        tdTrading.addToWatchlist(studentA.getId(), "NSE:RELIANCE");

        // Flush to DB & clear JPA persistence context to simulate fresh application read after restart
        entityManager.flush();
        entityManager.clear();

        // Verify persisted records load cleanly from DB for owner A
        mockMvc.perform(get("/api/incomes/" + incomeId).with(authentication(studentAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Research Grant"));
        mockMvc.perform(get("/api/expenses/" + expenseId).with(authentication(studentAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Books & Lab"));
        mockMvc.perform(get("/api/budgets").with(authentication(studentAAuth)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/savings/" + goalId).with(authentication(studentAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Emergency Reserve"));
        mockMvc.perform(get("/api/debts/" + debtId).with(authentication(studentAAuth)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/subscriptions/" + subId).with(authentication(studentAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cloud IDE Pro"));

        // Verify Virtual Trading balances, holdings, transactions & watchlist survived persistence context clear
        var reloadedPortfolio = tdTrading.getPortfolio(studentA.getId());
        assertEquals(0, reloadedPortfolio.cashBalance().compareTo(new BigDecimal("93000.00")));
        assertEquals(1, reloadedPortfolio.holdings().size());
        assertEquals("RELIANCE", reloadedPortfolio.holdings().get(0).symbol());
        assertEquals(1, reloadedPortfolio.transactions().size());
        assertEquals(1, reloadedPortfolio.orders().size());
        assertEquals(1, reloadedPortfolio.watchlist().size());

        // Cross-user isolation checks (User B must be blocked with 403/400 and sees empty virtual portfolio)
        mockMvc.perform(get("/api/incomes/" + incomeId).with(authentication(studentBAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/expenses/" + expenseId).with(authentication(studentBAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/budgets/" + budgetId).with(authentication(studentBAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/savings/" + goalId).with(authentication(studentBAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/debts/" + debtId).with(authentication(studentBAuth)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/subscriptions/" + subId).with(authentication(studentBAuth)))
                .andExpect(status().isForbidden());

        var bPortfolio = tdTrading.getPortfolio(studentB.getId());
        assertEquals(0, bPortfolio.cashBalance().compareTo(new BigDecimal("100000.00")));
        assertTrue(bPortfolio.holdings().isEmpty());
        assertTrue(bPortfolio.watchlist().isEmpty());
    }

    @Test
    @DisplayName("Production Render host redirects OAuth callback and SPA page hits back to Vercel domain")
    void productionRenderHostRedirectsFrontendRoutesToVercel() {
        ProductionFrontendRedirectController controller = new ProductionFrontendRedirectController();
        ReflectionTestUtils.setField(controller, "frontendUrl", "https://finova-smart-money.vercel.app");

        org.springframework.mock.web.MockHttpServletRequest cbReq =
                new org.springframework.mock.web.MockHttpServletRequest("GET", "/settings/connected-apps/callback");
        cbReq.setServerName("finova-backend-dno8.onrender.com");
        cbReq.setQueryString("code=testcode&state=abc_guest_AUTH");

        var cbRes = controller.redirectToVercelFrontend(cbReq);
        assertEquals(302, cbRes.getStatusCode().value());
        assertEquals("https://finova-smart-money.vercel.app/settings/connected-apps/callback?code=testcode&state=abc_guest_AUTH",
                cbRes.getHeaders().getLocation().toString());

        for (String spaRoute : List.of("/dashboard", "/settings/connected-apps", "/income")) {
            org.springframework.mock.web.MockHttpServletRequest spaReq =
                    new org.springframework.mock.web.MockHttpServletRequest("GET", spaRoute);
            spaReq.setServerName("finova-backend-dno8.onrender.com");
            var spaRes = controller.redirectToVercelFrontend(spaReq);
            assertEquals(302, spaRes.getStatusCode().value());
            assertEquals("https://finova-smart-money.vercel.app" + spaRoute,
                    spaRes.getHeaders().getLocation().toString());
        }

        org.springframework.mock.web.MockHttpServletRequest localReq =
                new org.springframework.mock.web.MockHttpServletRequest("GET", "/dashboard");
        localReq.setServerName("localhost");
        var localRes = controller.redirectToVercelFrontend(localReq);
        assertEquals(404, localRes.getStatusCode().value());
    }
}
