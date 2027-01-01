
package com.hamzaerfan.devaccess;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mock.web.MockHttpSession;
import com.hamzaerfan.devaccess.client.AnalysisClient;
import com.hamzaerfan.devaccess.dto.AnalysisResponse;
import com.hamzaerfan.devaccess.dto.AnalysisResults;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.repository.UserRepository;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.hamcrest.Matchers.nullValue;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class DevaccessBackendApplicationTests {

    private static final String TEST_EMAIL = "devaccess-test@example.com";
    private static final String TEST_PASSWORD = "DevAccess-Test-Password-123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AnalysisClient analysisClient;


    @BeforeEach
    void setUp() {
        User user = userRepository.findByEmail(TEST_EMAIL)
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setFullName("DevAccess Test User");
                    newUser.setEmail(TEST_EMAIL);
                    newUser.setPasswordHash("test-password-hash");
                    newUser.setAgeCategory("18+");
                    newUser.setEmailVerified(true);
                    newUser.setEnabled(true);
                    newUser.setCreatedAt(Instant.now());
                    return userRepository.save(newUser);
                });

        user.setPasswordHash(passwordEncoder.encode(TEST_PASSWORD));
        user.setAgeCategory("18+");
        user.setEmailVerified(true);
        user.setEnabled(true);
        userRepository.saveAndFlush(user);

        AnalysisResults results = new AnalysisResults();
        results.setPasses(List.of());
        results.setViolations(List.of());
        results.setIncomplete(List.of());

        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("completed");
        response.setResults(results);
        response.setError(null);

        when(analysisClient.scan("https://example.com"))
                .thenReturn(response);
    }


    @Test
    void registrationRejectsUsersUnder18() throws Exception {
        String email = "underage-" + java.util.UUID.randomUUID() + "@example.com";
        String dateOfBirth = LocalDate.now().minusYears(17).toString();
        String requestBody = """
                {
                    "fullName": "Underage Test User",
                    "email": "%s",
                    "password": "DevAccess-Test-Password-123!",
                    "dateOfBirth": "%s"
                }
                """.formatted(email, dateOfBirth);

        mockMvc.perform(
                post("/api/auth/register")
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isForbidden());

        assertFalse(userRepository.existsByEmail(email));
    }

    @Test
    void registrationAcceptsUsersExactly18() throws Exception {
        String email = "adult-" + java.util.UUID.randomUUID() + "@example.com";
        String dateOfBirth = LocalDate.now().minusYears(18).toString();
        String requestBody = """
                {
                    "fullName": "Adult Test User",
                    "email": "%s",
                    "password": "DevAccess-Test-Password-123!",
                    "dateOfBirth": "%s"
                }
                """.formatted(email, dateOfBirth);

        mockMvc.perform(
                post("/api/auth/register")
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.ageCategory").value("18+"));

        org.junit.jupiter.api.Assertions.assertTrue(userRepository.existsByEmail(email));
    }

    @Test
    void legacyUnder18AgeCategoriesCannotSignIn() throws Exception {
        for (String ageCategory : List.of("13-15", "16-17")) {
            String email = "legacy-underage-" + java.util.UUID.randomUUID() + "@example.com";
            User legacyUser = new User();
            legacyUser.setFullName("Legacy Underage User");
            legacyUser.setEmail(email);
            legacyUser.setPasswordHash(passwordEncoder.encode(TEST_PASSWORD));
            legacyUser.setAgeCategory(ageCategory);
            legacyUser.setEmailVerified(true);
            legacyUser.setEnabled(true);
            legacyUser.setCreatedAt(Instant.now());
            legacyUser = userRepository.saveAndFlush(legacyUser);

            String requestBody = """
                    {
                        "email": "%s",
                        "password": "%s"
                    }
                    """.formatted(email, TEST_PASSWORD);

            try {
                mockMvc.perform(
                        post("/api/auth/login")
                            .with(csrf())
                            .contentType("application/json")
                            .content(requestBody)
                )
                    .andExpect(status().isUnauthorized());
            } finally {
                userRepository.deleteById(legacyUser.getId());
            }
        }
    }

    @Test
    void contextLoads() {
    }

    @Test
    void scanIsCreatedForAuthenticatedUser() throws Exception {
        String requestBody = """
                {
                    "url": "https://example.com"
                }
                """;

        mockMvc.perform(
                post("/api/scans")
                    .with(user(TEST_EMAIL))
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.url").value("https://example.com"))
            .andExpect(jsonPath("$.scannedAt").exists())
            .andExpect(jsonPath("$.scanResults.status").value("completed"))
            .andExpect(jsonPath("$.scanResults.error").value(nullValue()))
            .andExpect(jsonPath("$.scanResults.results.passes").isArray())
            .andExpect(jsonPath("$.scanResults.results.violations").isArray())
            .andExpect(jsonPath("$.scanResults.results.incomplete").isArray());
    }

    @Test
    void helloEndpointReturnsExpectedResponse() throws Exception {
        mockMvc.perform(
                get("/api/hello")
                    .with(user(TEST_EMAIL))
        )
            .andExpect(status().isOk())
            .andExpect(content().string("Devaccess backend is running"));
    }

    @Test
    void successfulLoginCreatesSessionAndAuthenticatesCurrentUser() throws Exception {
        String requestBody = """
                {
                    "email": "devaccess-test@example.com",
                    "password": "DevAccess-Test-Password-123!"
                }
                """;

        var loginResult = mockMvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(TEST_EMAIL))
            .andReturn();

        MockHttpSession session =
                (MockHttpSession) loginResult.getRequest().getSession(false);

        org.junit.jupiter.api.Assertions.assertNotNull(
                session,
                "Successful login should create a session"
        );

        mockMvc.perform(
                get("/api/auth/me").session(session)
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(TEST_EMAIL))
            .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidPasswordReturns401() throws Exception {
        String requestBody = """
                {
                    "email": "devaccess-test@example.com",
                    "password": "Definitely-Wrong-Password!"
                }
                """;

        mockMvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithoutCsrfTokenReturns403() throws Exception {
        String requestBody = """
                {
                    "email": "devaccess-test@example.com",
                    "password": "DevAccess-Test-Password-123!"
                }
                """;

        mockMvc.perform(
                post("/api/auth/login")
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isForbidden());
    }

    @Test
    void successfulLoginInvalidatesOldSessionCsrfTokenAndRequiresFreshToken() throws Exception {

        // 1. Obtain a CSRF token and the session that stores it.
        MvcResult csrfResult = mockMvc.perform(
                get("/api/auth/csrf")
        )
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession session =
                (MockHttpSession) csrfResult.getRequest().getSession(false);

        assertNotNull(session, "Fetching a CSRF token should create a session");

        JsonNode oldTokenResponse =
                objectMapper.readTree(csrfResult.getResponse().getContentAsString());

        String oldToken = oldTokenResponse.get("token").asText();
        String headerName = oldTokenResponse.get("headerName").asText();

        org.junit.jupiter.api.Assertions.assertEquals(
                "X-CSRF-TOKEN",
                headerName,
                "The API should expose the session-backed CSRF header"
        );

        // 2. Log in with the token from the pre-authentication session.
        String requestBody = """
                {
                    "email": "devaccess-test@example.com",
                    "password": "DevAccess-Test-Password-123!"
                }
                """;

        MvcResult loginResult = mockMvc.perform(
                post("/api/auth/login")
                    .session(session)
                    .header(headerName, oldToken)
                    .contentType("application/json")
                    .content(requestBody)
        )
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession authenticatedSession =
                (MockHttpSession) loginResult.getRequest().getSession(false);

        assertNotNull(authenticatedSession, "Successful login should retain an authenticated session");

        // 3. The pre-authentication CSRF token must no longer authorise unsafe requests.
        mockMvc.perform(
                post("/api/scans")
                    .session(authenticatedSession)
                    .header(headerName, oldToken)
                    .contentType("application/json")
                    .content("""
                        {
                            "url": "https://example.com"
                        }
                        """)
        )
            .andExpect(status().isForbidden());

        // 4. Fetch a fresh token after authentication.
        MvcResult freshCsrfResult = mockMvc.perform(
                get("/api/auth/csrf").session(authenticatedSession)
        )
            .andExpect(status().isOk())
            .andReturn();

        JsonNode freshTokenResponse =
                objectMapper.readTree(freshCsrfResult.getResponse().getContentAsString());

        String freshToken = freshTokenResponse.get("token").asText();

        org.junit.jupiter.api.Assertions.assertNotEquals(
                oldToken,
                freshToken,
                "CSRF token should be regenerated after successful login"
        );

        // 5. The authenticated session can make an unsafe request with the new token.
        mockMvc.perform(
                post("/api/scans")
                    .session(authenticatedSession)
                    .header(headerName, freshToken)
                    .contentType("application/json")
                    .content("""
                        {
                            "url": "https://example.com"
                        }
                        """)
        )
            .andExpect(status().isOk());
    }
}
