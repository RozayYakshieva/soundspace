package com.soundspace.auth;

import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.ITokenGenerator;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(SessionSecurityTest.Config.class)
@TestPropertySource(properties = "soundspace.auth.allowed-origin=http://127.0.0.1:5173")
class SessionSecurityTest {
    private static final String ORIGIN = "http://127.0.0.1:5173";
    private static final String REGISTER = "/api/v1/auth/register";
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String SESSION = "/api/v1/auth/session";
    private static final String PRIVATE_ROUTE = "/api/v1/private";
    private static final String COOKIE_NAME = "SOUNDSPACE_SESSION";
    private static final String TOKEN = "test-session-token";
    private static final String TOKEN_HASH = "7a16f44e82f892c5db994ff1fe2c468656ad31af77ebe04b1d02be3bf8d4cc8e";
    private static final UUID USER_ID = UUID.fromString("5b249eff-6013-4f82-a597-34a0dddc6d09");
    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final Duration LIFETIME = Duration.ofDays(7);
    private static final String PASSWORD = "valid-pass-1";
    private static final String VALID_LOGIN = """
            {"email":" Alice@Example.test ","password":"valid-pass-1"}
            """;
    private static final String VALID_REGISTRATION = """
            {"email":"alice@example.test","password":"valid-pass-1","name":"Alice"}
            """;
    private static final String AUTH_REQUIRED = """
            {"errors":{"auth":"Sign-in required."}}
            """;
    private static final String INVALID_CREDENTIALS = """
            {"errors":{"auth":"Incorrect email address or password."}}
            """;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter security;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private UserAccountRepository accounts;

    @Autowired
    private RegistrationService registration;

    @Autowired
    private ITokenGenerator tokens;

    @Autowired
    private IClock clock;

    @Autowired
    private PasswordEncoder passwords;

    private final Map<String, StoredSession> storedSessions = new HashMap<>();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(sessions, accounts, registration, tokens, clock);
        when(clock.now()).thenReturn(NOW);
        when(tokens.newToken()).thenReturn(TOKEN);
        doAnswer(call -> {
            storedSessions.put(call.getArgument(0), new StoredSession(call.getArgument(1), call.getArgument(2)));
            return null;
        }).when(sessions).insert(anyString(), any(), any());
        when(sessions.findActiveUserId(anyString(), any())).thenAnswer(call -> {
            Instant now = call.getArgument(1);
            return Optional.ofNullable(storedSessions.get((String) call.getArgument(0)))
                    .filter(session -> session.expiresAt().isAfter(now))
                    .map(StoredSession::userId);
        });
        doAnswer(call -> {
            storedSessions.remove((String) call.getArgument(0));
            return null;
        }).when(sessions).revoke(anyString());

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .addFilters(security)
                .build();
    }

    @Test
    void issuedSessionDescriptionDoesNotExposeTheToken() {
        var session = new SessionService.IssuedSession(USER_ID, TOKEN);
        assertThat(session.toString()).contains(USER_ID.toString()).doesNotContain(TOKEN);
    }

    @Test
    void loginIssuesCookieAndStoresOnlyItsHashWithSevenDayExpiration() throws Exception {
        allowLogin();
        var result = mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(VALID_LOGIN)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(COOKIE_NAME + "=" + TOKEN),
                        containsString("Max-Age=604800"), containsString("HttpOnly"),
                        containsString("SameSite=Lax"), containsString("Path=/"), not(containsString("Secure")))))
                .andExpect(content().string(""))
                .andReturn();

        assertThat(storedSessions).containsExactlyEntriesOf(Map.of(
                TOKEN_HASH, new StoredSession(USER_ID, NOW.plus(LIFETIME))));
        assertThat(result.getRequest().getSession(false)).isNull();

        mvc.perform(get(PRIVATE_ROUTE).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"userId\":\"" + USER_ID + "\"}"));
        mvc.perform(get(PRIVATE_ROUTE)).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionEndpointReturnsTheCurrentProfileAndServerExpiration() throws Exception {
        Instant expiry = NOW.plus(LIFETIME);
        storedSessions.put(TOKEN_HASH, new StoredSession(USER_ID, expiry));
        var details = mock(SessionRepository.SessionDetails.class);
        when(details.getUserId()).thenReturn(USER_ID);
        when(details.getEmail()).thenReturn("alice@example.test");
        when(details.getName()).thenReturn("Alice");
        when(details.getExpiresAt()).thenReturn(expiry);
        when(sessions.findActiveDetails(TOKEN_HASH, NOW)).thenReturn(Optional.of(details));

        mvc.perform(get(SESSION)).andExpect(status().isUnauthorized());
        mvc.perform(get(SESSION).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.email").value("alice@example.test"))
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.issuedAt").value(NOW.toEpochMilli()))
                .andExpect(jsonPath("$.expiresAt").value(expiry.toEpochMilli()))
                .andExpect(jsonPath("$.serverTime").value(NOW.toEpochMilli()))
                .andExpect(jsonPath("$.tokenHash").doesNotExist());

        when(clock.now()).thenReturn(expiry);
        mvc.perform(get(SESSION).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
    }

    @Test
    void sessionEndpointRejectsSessionRevokedAfterAuthentication() throws Exception {
        storedSessions.put(TOKEN_HASH, new StoredSession(USER_ID, NOW.plus(LIFETIME)));
        when(sessions.findActiveDetails(TOKEN_HASH, NOW)).thenAnswer(call -> {
            storedSessions.remove(TOKEN_HASH);
            return Optional.empty();
        });

        mvc.perform(get(SESSION).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(AUTH_REQUIRED))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void incorrectPasswordAndUnknownAccountHaveTheSameError() throws Exception {
        allowLogin();
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_LOGIN.replace(PASSWORD, "wrong-password")).header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_LOGIN.replace("Alice@", "Unknown@")).header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        verifyNoInteractions(tokens);
        assertThat(storedSessions).isEmpty();
    }

    @Test
    void logoutRevokesTheCurrentSessionAndClearsTheCookie() throws Exception {
        storedSessions.put(TOKEN_HASH, new StoredSession(USER_ID, NOW.plus(LIFETIME)));
        storedSessions.put("other-session-hash", new StoredSession(USER_ID, NOW.plus(LIFETIME)));

        mvc.perform(post(LOGOUT).cookie(new Cookie(COOKIE_NAME, TOKEN))
                        .header(HttpHeaders.REFERER, ORIGIN + "/library?tab=tracks"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(COOKIE_NAME + "=;"), containsString("Max-Age=0"),
                        containsString("HttpOnly"), containsString("SameSite=Lax"), containsString("Path=/"))));
        assertThat(storedSessions).containsOnlyKeys("other-session-hash");
        mvc.perform(get(PRIVATE_ROUTE).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
    }

    @Test
    void absentInvalidAndExpiredSessionsReturnTheAuthorizationError() throws Exception {
        storedSessions.put(TOKEN_HASH, new StoredSession(USER_ID, NOW.plus(LIFETIME)));
        when(clock.now()).thenReturn(NOW.plus(LIFETIME));

        mvc.perform(get(PRIVATE_ROUTE)).andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(get(PRIVATE_ROUTE).cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(get(PRIVATE_ROUTE).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(post(LOGOUT)).andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        assertThat(storedSessions).containsOnlyKeys(TOKEN_HASH);
    }

    @Test
    void registrationAndHealthArePublicWhileOtherAuthMethodsRequireASession() throws Exception {
        when(registration.register("alice@example.test", "Alice", PASSWORD)).thenReturn(Optional.of(USER_ID));
        mvc.perform(post(REGISTER).contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"id\":\"" + USER_ID + "\"}"));
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get(REGISTER)).andExpect(status().isUnauthorized());
        mvc.perform(get(LOGIN)).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }

    @Test
    void missingOriginAndRefererRejectMutationsEvenOnPublicEndpoints() throws Exception {
        storedSessions.put(TOKEN_HASH, new StoredSession(USER_ID, NOW.plus(LIFETIME)));
        mvc.perform(post(REGISTER).contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION))
                .andExpect(status().isForbidden())
                .andExpect(content().json("{\"errors\":{\"auth\":\"Request origin is not allowed.\"}}"));
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(VALID_LOGIN))
                .andExpect(status().isForbidden());
        mvc.perform(post(LOGOUT).cookie(new Cookie(COOKIE_NAME, TOKEN)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(accounts, registration, tokens);
        assertThat(storedSessions).containsOnlyKeys(TOKEN_HASH);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "https://127.0.0.1:5173", "http://127.0.0.1:8080",
            "http://127.0.0.1.example.test:5173", "http://127.0.0.1:5173/path"})
    void invalidOriginCannotFallBackToAValidReferer(String origin) throws Exception {
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(VALID_LOGIN)
                        .header(HttpHeaders.ORIGIN, origin).header(HttpHeaders.REFERER, ORIGIN + "/login"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(accounts, tokens);
    }

    @Test
    void rejectsMultipleOriginHeadersAndCrossOriginReferer() throws Exception {
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(VALID_LOGIN)
                        .header(HttpHeaders.ORIGIN, ORIGIN, "https://example.test"))
                .andExpect(status().isForbidden());
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(VALID_LOGIN)
                        .header(HttpHeaders.REFERER, "https://example.test/login"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(accounts, tokens);
    }

    @Test
    void productionUsesSecureForBothIssuingAndClearingTheCookie() {
        MockEnvironment environment = new MockEnvironment().withProperty("spring.profiles.active", "production");
        SessionCookie cookie = new SessionCookie(environment);

        assertThat(cookie.issue(TOKEN).isSecure()).isTrue();
        assertThat(cookie.clear().isSecure()).isTrue();
        assertThat(cookie.clear().getMaxAge()).isEqualTo(Duration.ZERO);
    }

    private void allowLogin() {
        UserAccount account = mock(UserAccount.class);
        when(account.id()).thenReturn(USER_ID);
        when(account.passwordHash()).thenReturn(passwords.encode(PASSWORD));
        when(accounts.findByEmailIgnoringCase("Alice@Example.test")).thenReturn(Optional.of(account));
    }

    private record StoredSession(UUID userId, Instant expiresAt) {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({SecurityConfiguration.class, SessionController.class, SessionService.class, SessionCookie.class,
            SecurityContextCurrentUser.class, RegistrationController.class, PasswordConfiguration.class,
            TestEndpoints.class})
    static class Config {
        @Bean
        UserAccountRepository accounts() {
            return mock(UserAccountRepository.class);
        }

        @Bean
        SessionRepository sessions() {
            return mock(SessionRepository.class);
        }

        @Bean
        RegistrationService registration() {
            return mock(RegistrationService.class);
        }

        @Bean
        IClock clock() {
            return mock(IClock.class);
        }

        @Bean
        ITokenGenerator tokens() {
            return mock(ITokenGenerator.class);
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }
    }

    @RestController
    static class TestEndpoints {
        private final ICurrentUser currentUser;

        TestEndpoints(ICurrentUser currentUser) {
            this.currentUser = currentUser;
        }

        @GetMapping(PRIVATE_ROUTE)
        Map<String, UUID> privateRoute() {
            return Map.of("userId", currentUser.userId());
        }

        @GetMapping("/actuator/health")
        Map<String, String> health() {
            return Map.of("status", "UP");
        }
    }
}
