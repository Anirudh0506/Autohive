package com.autohive.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.autohive.common.storage.StorageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Spring context against a real PostgreSQL (so Flyway migrations and constraints are exercised).
 * Uses Testcontainers by default. Set TEST_DB_URL / TEST_DB_USER / TEST_DB_PASSWORD to use an existing database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSupportConfig.class)
public abstract class IntegrationTestBase {

    public static final String PASSWORD = "Str0ngPassw0rd";
    public static final String ADMIN_EMAIL = "admin@test.autohive.local";
    public static final String ADMIN_PASSWORD = "Admin-Test-1234";
    private static final String REFRESH_COOKIE = "ah_refresh";

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 100_000_000L);

    private static PostgreSQLContainer<?> postgres;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("TEST_DB_URL");
        if (url != null && !url.isBlank()) {
            registry.add("spring.datasource.url", () -> url);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USER", "autohive"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
            return;
        }
        synchronized (IntegrationTestBase.class) {
            if (postgres == null) {
                postgres = new PostgreSQLContainer<>("postgres:16-alpine");
                postgres.start();
            }
        }
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected org.springframework.jdbc.core.JdbcTemplate jdbc;
    @MockitoBean protected StorageService storage;

    /** A registered, logged-in user for tests. */
    public record TestUser(String id, String email, String phone, String password, String accessToken, Cookie refresh) {
        public String bearer() {
            return "Bearer " + accessToken;
        }
    }

    protected static String uniqueEmail() {
        return "user" + SEQ.incrementAndGet() + "@test.autohive.local";
    }

    /** Valid Indian mobile, unique per call. Returns the 10 national digits. */
    protected static String uniquePhone() {
        return "9" + String.format("%09d", SEQ.incrementAndGet() % 1_000_000_000L);
    }

    protected MockHttpServletRequestBuilder postJson(String url, Object body) throws Exception {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    protected TestUser register() throws Exception {
        String email = uniqueEmail();
        String phone = uniquePhone();
        MvcResult res = mvc.perform(postJson(
                        "/api/v1/auth/register",
                        Map.of("email", email, "phone", phone, "password", PASSWORD, "fullName", "Test User")))
                .andReturn();
        if (res.getResponse().getStatus() != 201) {
            throw new AssertionError("register failed: " + res.getResponse().getStatus() + " " + res.getResponse().getContentAsString());
        }
        return fromAuthResult(res, email, "+91" + phone, PASSWORD);
    }

    protected TestUser loginAs(String identifier, String password) throws Exception {
        MvcResult res = mvc.perform(postJson("/api/v1/auth/login", Map.of("identifier", identifier, "password", password)))
                .andReturn();
        if (res.getResponse().getStatus() != 200) {
            throw new AssertionError("login failed: " + res.getResponse().getStatus() + " " + res.getResponse().getContentAsString());
        }
        return fromAuthResult(res, identifier, null, password);
    }

    protected TestUser admin() throws Exception {
        return loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected TestUser fromAuthResult(MvcResult res, String email, String phone, String password) throws Exception {
        String body = res.getResponse().getContentAsString();
        return new TestUser(
                JsonPath.read(body, "$.data.user.id"),
                email,
                phone,
                password,
                JsonPath.read(body, "$.data.accessToken"),
                res.getResponse().getCookie(REFRESH_COOKIE));
    }
}
