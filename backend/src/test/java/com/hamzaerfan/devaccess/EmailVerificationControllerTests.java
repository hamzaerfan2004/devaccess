package com.hamzaerfan.devaccess;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.repository.UserRepository;
import com.hamzaerfan.devaccess.service.EmailVerificationService;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
@TestPropertySource(properties = {
    "devaccess.email.enabled=true",
    "spring.mail.username=test-sender@example.com",
    "devaccess.frontend.base-url=https://devaccess.example"
})
@Transactional
class EmailVerificationControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailVerificationService verificationService;

    @MockitoBean
    private JavaMailSender mailSender;

    private User user;
    private String rawToken;

    @BeforeEach
    void setUp() throws Exception {
        user = new User();
        user.setFullName("Controller Verification Test");
        user.setEmail("controller-verification-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("test-password-hash");
        user.setAgeCategory("18+");
        user.setEmailVerified(false);
        user.setEnabled(true);
        user.setCreatedAt(Instant.now());

        user = userRepository.saveAndFlush(user);

        verificationService.createVerificationToken(user);

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(messageCaptor.capture());

        String emailText = messageCaptor.getValue().getText();

        Matcher matcher = Pattern.compile(
                "https://devaccess\\.example/verify-email\\?token=([A-Za-z0-9_-]+)"
        ).matcher(emailText);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Could not extract verification token from test email."
            );
        }

        rawToken = matcher.group(1);
    }

    @Test
    void resendEndpointReturnsGenericResponseForExistingUnverifiedAddress() throws Exception {
        mockMvc.perform(
                post("/api/auth/resend-verification")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"" + user.getEmail() + "\"}")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("If an unverified account exists for that address, a verification email will be sent."));
    }

    @Test
    void resendEndpointReturnsSameGenericResponseForUnknownAddress() throws Exception {
        mockMvc.perform(
                post("/api/auth/resend-verification")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"unknown-" + UUID.randomUUID() + "@example.com\"}")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("If an unverified account exists for that address, a verification email will be sent."));
    }

    @Test
    void validPostWithCsrfVerifiesEmail() throws Exception {
        mockMvc.perform(
                post("/api/auth/verify-email")
                    .param("token", rawToken)
                    .with(csrf())
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message")
                    .value("Email verified successfully. You can now log in."));

        User updatedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertTrue(updatedUser.isEmailVerified());
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(
                post("/api/auth/verify-email")
                    .param("token", rawToken)
        )
            .andExpect(status().isForbidden());

        User unchangedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertFalse(unchangedUser.isEmailVerified());
    }

    @Test
    void getVerificationRequestIsRejected() throws Exception {
        mockMvc.perform(
                get("/api/auth/verify-email")
                    .param("token", rawToken)
        )
            .andExpect(status().isUnauthorized());

        User unchangedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertFalse(unchangedUser.isEmailVerified());
    }
}
