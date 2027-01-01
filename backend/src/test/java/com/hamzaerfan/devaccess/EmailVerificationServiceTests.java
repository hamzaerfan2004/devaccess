
package com.hamzaerfan.devaccess;

import static org.junit.jupiter.api.Assertions.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.mockito.ArgumentCaptor;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import com.hamzaerfan.devaccess.entity.EmailVerificationToken;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.exception.ExpiredVerificationTokenException;
import com.hamzaerfan.devaccess.repository.EmailVerificationTokenRepository;
import com.hamzaerfan.devaccess.repository.UserRepository;
import com.hamzaerfan.devaccess.service.EmailVerificationService;

@ActiveProfiles("test")
@SpringBootTest
@TestPropertySource(properties = {
    "devaccess.email.enabled=true",
    "spring.mail.username=test-sender@example.com",
    "devaccess.frontend.base-url=https://devaccess.example"
})
@Transactional
class EmailVerificationServiceTests {

    @Autowired
    private EmailVerificationService verificationService;

    @Autowired
    private EmailVerificationTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private JavaMailSender mailSender;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setFullName("Verification Test User");
        user.setEmail("verification-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("test-password-hash");
        user.setAgeCategory("18+");
        user.setEmailVerified(false);
        user.setEnabled(true);
        user.setCreatedAt(Instant.now());

        user = userRepository.saveAndFlush(user);
    }

    @AfterEach
    void tearDown() {
        tokenRepository.deleteByUserId(user.getId());
        userRepository.delete(user);
    }

    @Test
    void createsHashedTokenAndSendsVerificationEmail() throws Exception {

        verificationService.createVerificationToken(user);

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(messageCaptor.capture());

        SimpleMailMessage message = messageCaptor.getValue();

        assertEquals(
                "test-sender@example.com",
                message.getFrom()
        );

        assertArrayEquals(
                new String[]{user.getEmail()},
                message.getTo()
        );

        assertEquals(
                "Verify your DevAccess email address",
                message.getSubject()
        );

        assertNotNull(message.getText());

        Matcher matcher = Pattern.compile(
                "https://devaccess\\.example/verify-email\\?token=([A-Za-z0-9_-]+)"
        ).matcher(message.getText());

        assertTrue(matcher.find(), "Verification link should be in the email");

        String rawToken = matcher.group(1);
        String tokenHash = hashToken(rawToken);

        EmailVerificationToken storedToken =
                tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow();

        assertEquals(user.getId(), storedToken.getUser().getId());
        assertNotEquals(rawToken, storedToken.getTokenHash());
        assertTrue(storedToken.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void resendCreatesFreshHashedTokenAndSendsEmail() throws Exception {
        verificationService.resendVerification(user.getEmail());

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        assertArrayEquals(new String[]{user.getEmail()}, messageCaptor.getValue().getTo());

        EmailVerificationToken storedToken =
                tokenRepository.findByUserId(user.getId()).orElseThrow();
        assertTrue(storedToken.getExpiresAt().isAfter(Instant.now()));
        assertEquals(64, storedToken.getTokenHash().length());
    }

    @Test
    void resendCooldownPreventsRepeatedEmailSends() {
        verificationService.resendVerification(user.getEmail());
        verificationService.resendVerification(user.getEmail());

        verify(mailSender, times(1)).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void resendReplacesAnExistingVerificationTokenAfterCooldown() throws Exception {
        String previousRawToken = "previous-test-token-" + UUID.randomUUID();
        saveToken(
                previousRawToken,
                Instant.now().plusSeconds(300),
                Instant.now().minusSeconds(61)
        );
        String previousHash = hashToken(previousRawToken);

        verificationService.resendVerification(user.getEmail());

        EmailVerificationToken replacement =
                tokenRepository.findByUserId(user.getId()).orElseThrow();
        assertNotEquals(previousHash, replacement.getTokenHash());
        assertTrue(tokenRepository.findByTokenHash(previousHash).isEmpty());
        verify(mailSender, times(1)).send(
                org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void resendForUnknownAddressDoesNotSendEmail() {
        verificationService.resendVerification("unknown-" + UUID.randomUUID() + "@example.com");

        verify(mailSender, never()).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void resendForVerifiedAccountDoesNotSendEmail() {
        user.setEmailVerified(true);
        userRepository.saveAndFlush(user);

        verificationService.resendVerification(user.getEmail());

        verify(mailSender, never()).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void successfullyVerifiesEmailAndDeletesToken() throws Exception {
        String rawToken = "valid-test-token";

        saveToken(rawToken, Instant.now().plusSeconds(300));

        verificationService.verifyEmail(rawToken);

        User updatedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertTrue(updatedUser.isEmailVerified());
        assertTrue(tokenRepository.findByTokenHash(hashToken(rawToken))
                .isEmpty());
    }

    @Test
    void deletesExpiredTokenEvenWhenVerificationFails() throws Exception {
        String rawToken = "expired-test-token";

        saveToken(rawToken, Instant.now().minusSeconds(60));

        assertThrows(
                ExpiredVerificationTokenException.class,
                () -> verificationService.verifyEmail(rawToken)
        );

        assertTrue(tokenRepository.findByTokenHash(hashToken(rawToken))
                .isEmpty());

        User unchangedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertFalse(unchangedUser.isEmailVerified());
    }

    @Test
    void rejectsUnknownToken() {
        assertThrows(
                IllegalArgumentException.class,
                () -> verificationService.verifyEmail("unknown-test-token")
        );
    }

    @Test
    void rejectsBlankToken() {
        assertThrows(
                IllegalArgumentException.class,
                () -> verificationService.verifyEmail(" ")
        );
    }

    @Test
    void rejectsNullToken() {
        assertThrows(
                IllegalArgumentException.class,
                () -> verificationService.verifyEmail(null)
        );
    }

    private void saveToken(String rawToken, Instant expiresAt)
            throws Exception {
        saveToken(rawToken, expiresAt, Instant.now());
    }

    private void saveToken(String rawToken, Instant expiresAt, Instant createdAt)
            throws Exception {

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash(hashToken(rawToken));
        token.setCreatedAt(createdAt);
        token.setExpiresAt(expiresAt);

        tokenRepository.saveAndFlush(token);
    }

    private String hashToken(String rawToken) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                rawToken.getBytes(StandardCharsets.UTF_8)
        );

        return HexFormat.of().formatHex(hash);
    }
}
