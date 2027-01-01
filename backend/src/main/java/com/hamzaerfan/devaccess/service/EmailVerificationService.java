package com.hamzaerfan.devaccess.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hamzaerfan.devaccess.entity.EmailVerificationToken;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.exception.ExpiredVerificationTokenException;
import com.hamzaerfan.devaccess.repository.EmailVerificationTokenRepository;
import com.hamzaerfan.devaccess.repository.UserRepository;

@Service
public class EmailVerificationService {

    private static final Logger logger =
            LoggerFactory.getLogger(EmailVerificationService.class);
    private static final SecureRandom secureRandom = new SecureRandom();
    private static final long RESEND_COOLDOWN_SECONDS = 60;

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final Environment environment;
    private final JavaMailSender mailSender;

    @Value("${devaccess.email-verification.log-link:false}")
    private boolean logVerificationLink;
    @Value("${devaccess.email.enabled:false}")
    private boolean emailEnabled;
    @Value("${devaccess.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;
    @Value("${spring.mail.username:}")
    private String mailUsername;

    public EmailVerificationService(
            EmailVerificationTokenRepository tokenRepository,
            UserRepository userRepository,
            Environment environment,
            JavaMailSender mailSender
    ) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.environment = environment;
        this.mailSender = mailSender;
    }

    @Transactional
    public void createVerificationToken(User user) {
        if (user.isEmailVerified()) {
            return;
        }

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(randomBytes);
        String tokenHash = hashToken(rawToken);

        tokenRepository.deleteByUserId(user.getId());
        // Ensure the previous unique user_id row is deleted before inserting its replacement.
        tokenRepository.flush();

        Instant now = Instant.now();
        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setUser(user);
        verificationToken.setTokenHash(tokenHash);
        verificationToken.setCreatedAt(now);
        verificationToken.setExpiresAt(now.plus(30, ChronoUnit.MINUTES));
        tokenRepository.save(verificationToken);

        String verificationLink = frontendBaseUrl.replaceAll("/+$", "")
                + "/verify-email?token=" + rawToken;

        if (emailEnabled) {
            sendVerificationEmail(user, verificationLink);
        }
        if (logVerificationLink && isDevelopmentProfileActive()) {
            logger.info("Development-only verification link: {}", verificationLink);
        }
    }

    /**
     * Always returns the same outcome to the caller. Unknown, verified, or
     * recently-resend addresses do not disclose account state.
     */
    @Transactional
    public void resendVerification(String emailAddress) {
        if (emailAddress == null || emailAddress.isBlank()) {
            return;
        }

        String email = emailAddress.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || user.isEmailVerified()) {
            return;
        }

        Instant now = Instant.now();
        EmailVerificationToken existing =
                tokenRepository.findByUserId(user.getId()).orElse(null);

        if (existing != null &&
                existing.getCreatedAt().isAfter(
                        now.minusSeconds(RESEND_COOLDOWN_SECONDS))) {
            return;
        }

        createVerificationToken(user);
    }

    private void sendVerificationEmail(User user, String verificationLink) {
        if (mailUsername == null || mailUsername.isBlank()) {
            throw new IllegalStateException(
                    "Email sending is enabled but the Gmail username is missing.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailUsername);
        message.setTo(user.getEmail());
        message.setSubject("Verify your DevAccess email address");
        message.setText(
                "Hello " + user.getFullName() + ",\n\n"
                + "Please verify your DevAccess email address using this link:\n\n"
                + verificationLink + "\n\n"
                + "This link expires in 30 minutes and can only be used once.\n\n"
                + "If you did not create this account, you can ignore this email.\n\n"
                + "Regards,\nThe DevAccess Team"
        );
        mailSender.send(message);
    }

    @Transactional(noRollbackFor = ExpiredVerificationTokenException.class)
    public void verifyEmail(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Verification token is required.");
        }

        String tokenHash = hashToken(rawToken);
        EmailVerificationToken verificationToken =
                tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Invalid or expired verification link."));

        if (verificationToken.getExpiresAt().isBefore(Instant.now())) {
            tokenRepository.delete(verificationToken);
            throw new ExpiredVerificationTokenException();
        }

        User user = verificationToken.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        tokenRepository.delete(verificationToken);
    }

    private boolean isDevelopmentProfileActive() {
        String[] activeProfiles = environment.getActiveProfiles();
        boolean devActive = Arrays.stream(activeProfiles)
                .anyMatch(profile -> profile.equalsIgnoreCase("dev"));
        boolean productionActive = Arrays.stream(activeProfiles)
                .anyMatch(profile -> profile.equalsIgnoreCase("prod")
                        || profile.equalsIgnoreCase("production"));
        return devActive && !productionActive;
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }
}
