package com.finova;

import com.finova.dto.education.EducationDtos.*;
import com.finova.entity.LearningResource;
import com.finova.exception.BadRequestException;
import com.finova.repository.LearningModuleRepository;
import com.finova.repository.LearningResourceRepository;
import com.finova.repository.LinkVerificationHistoryRepository;
import com.finova.service.LearningHubLinkService;
import com.finova.service.impl.LearningHubLinkServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.net.ssl.SSLSession;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
public class LearningLinkAuditSuiteTest {

    @Autowired private LearningModuleRepository moduleRepository;
    @Autowired private LearningResourceRepository resourceRepository;
    @Autowired private LinkVerificationHistoryRepository historyRepository;
    @Autowired private LearningHubLinkService linkService;
    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("Seeded Learning Hub has all 14 categories, 3 learning paths & zero broken AMFI URLs")
    void verifySeededCatalogAndRepairedLinks() {
        List<LearningCategoryDto> categories = linkService.listCategories();
        assertEquals(14, categories.size());
        assertTrue(categories.stream().allMatch(c -> c.resourceCount() >= 2),
                "Every one of the 14 categories should have >= 2 verified resources");

        assertFalse(linkService.listResources("ALL", "BEGINNER", "ALL").isEmpty());
        assertFalse(linkService.listResources("ALL", "INTERMEDIATE", "ALL").isEmpty());
        assertFalse(linkService.listResources("ALL", "ADVANCED", "ALL").isEmpty());

        // Broken URL must never remain seeded
        assertTrue(moduleRepository.findAll().stream()
                .noneMatch(m -> "https://www.amfiindia.com/investor-corner".equalsIgnoreCase(m.getReadingSourceUrl())));
        assertTrue(resourceRepository.findAll().stream()
                .noneMatch(r -> r.getUrl().contains("amfiindia.com/investor-corner")));
    }

    @Test
    @DisplayName("SSRF defense rejects localhost, private IPs, metadata IP & non-HTTP schemes")
    void verifySsrfGuards() {
        assertThrows(BadRequestException.class, () -> linkService.validatePublicHttpUrl("http://127.0.0.1:8080/actuator"));
        assertThrows(BadRequestException.class, () -> linkService.validatePublicHttpUrl("http://localhost:3306"));
        assertThrows(BadRequestException.class, () -> linkService.validatePublicHttpUrl("http://169.254.169.254/latest/meta-data/"));
        assertThrows(BadRequestException.class, () -> linkService.validatePublicHttpUrl("http://10.0.0.1/internal"));
        assertThrows(BadRequestException.class, () -> linkService.validatePublicHttpUrl("ftp://example.com/file.pdf"));
        assertThrows(BadRequestException.class, () -> linkService.validatePublicHttpUrl("https://user:pass@example.com"));
    }

    @Test
    @DisplayName("Link Health Monitor detects 404 broken, 301 redirect, YouTube oEmbed available & removed")
    void verifyHttpAndYoutubeProbeClassification() throws Exception {
        LearningHubLinkServiceImpl isolated = new LearningHubLinkServiceImpl(resourceRepository, historyRepository, req -> {
            String u = req.uri().toString();
            if (u.contains("youtube.com/oembed") && u.contains("GOOD_VID_ID")) {
                return stubResp(req.uri(), 200, "{\"title\":\"Stock Basics Lesson\",\"author_name\":\"Zerodha Varsity\"}", Map.of());
            }
            if (u.contains("youtube.com/oembed") && u.contains("DEAD_VID_ID")) {
                return stubResp(req.uri(), 404, "Not Found", Map.of());
            }
            if (u.equals("https://example.org/broken-course")) {
                return stubResp(req.uri(), 404, "<html><title>404</title></html>", Map.of());
            }
            if (u.equals("https://example.org/old-course")) {
                return stubResp(req.uri(), 301, "", Map.of("Location", List.of("https://example.org/new-course")));
            }
            return stubResp(req.uri(), 200, "<html><title>Verified Course Page</title></html>", Map.of());
        });

        LearningResource brokenRes = createTestResource("BROKEN", "https://example.org/broken-course", false);
        LearningResourceDto brokenChecked = isolated.verifySingleResource(brokenRes.getId());
        assertEquals("BROKEN", brokenChecked.verificationStatus());
        assertEquals(404, brokenChecked.httpStatusCode());

        LearningResource redirRes = createTestResource("REDIRECTED", "https://example.org/old-course", false);
        LearningResourceDto redirChecked = isolated.verifySingleResource(redirRes.getId());
        assertEquals("REDIRECTED", redirChecked.verificationStatus());
        assertEquals("https://example.org/new-course", redirChecked.resolvedUrl());

        LearningResource goodYt = createTestResource("YT-GOOD", "https://www.youtube.com/watch?v=GOOD_VID_ID", true);
        LearningResourceDto goodYtChecked = isolated.verifySingleResource(goodYt.getId());
        assertEquals("WORKING", goodYtChecked.verificationStatus());
        assertEquals("Stock Basics Lesson", goodYtChecked.youtubeTitle());

        LearningResource deadYt = createTestResource("YT-DEAD", "https://www.youtube.com/watch?v=DEAD_VID_ID", true);
        LearningResourceDto deadYtChecked = isolated.verifySingleResource(deadYt.getId());
        assertEquals("BROKEN", deadYtChecked.verificationStatus());

        // Replace broken URL with working official URL
        LearningResourceDto replaced = isolated.replaceResourceUrl(brokenRes.getId(),
                new ReplaceLearningUrlRequest("https://example.org/new-course", "Updated Official Course", null, "Replaced 404"));
        assertEquals("WORKING", replaced.verificationStatus());
        assertEquals("https://example.org/new-course", replaced.url());
    }

    @Test
    @WithMockUser(username = "student@edu.in", roles = "STUDENT")
    @DisplayName("RBAC prevents students from reading/triggering admin link health while allowing resource reads")
    void verifyLearningEndpointsSecurity() throws Exception {
        mockMvc.perform(get("/api/learning/resources")).andExpect(status().isOk());
        mockMvc.perform(get("/api/learning/categories")).andExpect(status().isOk());
        mockMvc.perform(get("/api/learning/link-health")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/learning/verify-links").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    private LearningResource createTestResource(String tag, String url, boolean yt) {
        LearningResource r = new LearningResource();
        r.setCategory("STOCK_BASICS");
        r.setLearningPath("BEGINNER");
        r.setResourceType(yt ? "VIDEO" : "WEBSITE");
        r.setTitle("Test " + tag);
        r.setProviderName("Test Provider");
        r.setUrl(url);
        r.setIsYoutube(yt);
        r.setIsActive(true);
        return resourceRepository.save(r);
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> stubResp(URI uri, int code, String body, Map<String, List<String>> headers) {
        return new HttpResponse<>() {
            @Override public int statusCode() { return code; }
            @Override public HttpRequest request() { return null; }
            @Override public Optional<HttpResponse<String>> previousResponse() { return Optional.empty(); }
            @Override public HttpHeaders headers() { return HttpHeaders.of(headers, (k, v) -> true); }
            @Override public String body() { return body; }
            @Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
            @Override public URI uri() { return uri; }
            @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
        };
    }
}
