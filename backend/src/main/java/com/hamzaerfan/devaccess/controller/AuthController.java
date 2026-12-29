
package com.hamzaerfan.devaccess.controller;

import java.util.Locale;
import java.util.Map;

import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hamzaerfan.devaccess.dto.LoginRequest;
import com.hamzaerfan.devaccess.dto.LoginResponse;
import com.hamzaerfan.devaccess.dto.RegisterRequest;
import com.hamzaerfan.devaccess.dto.RegisterResponse;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.repository.UserRepository;
import com.hamzaerfan.devaccess.service.AuthService;
import com.hamzaerfan.devaccess.service.EmailVerificationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final EmailVerificationService emailVerificationService;

    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    private final SessionAuthenticationStrategy sessionAuthenticationStrategy =
        new ChangeSessionIdAuthenticationStrategy();
    private final CsrfAuthenticationStrategy csrfAuthenticationStrategy;

    public AuthController(
            AuthService authService,
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            EmailVerificationService emailVerificationService,
            CsrfAuthenticationStrategy csrfAuthenticationStrategy
    ) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.emailVerificationService = emailVerificationService;
        this.csrfAuthenticationStrategy = csrfAuthenticationStrategy;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        RegisterResponse response = authService.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of(
                "token", csrfToken.getToken(),
                "headerName", csrfToken.getHeaderName()
        );
    }

    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                email,
                                request.getPassword()
                        )
                );

        // Ensure a session exists before rotating its ID.
        httpRequest.getSession(true);

        sessionAuthenticationStrategy.onAuthentication(
                authentication,
                httpRequest,
                httpResponse
        );

        csrfAuthenticationStrategy.onAuthentication(
                authentication,
                httpRequest,
                httpResponse
        );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(
                context,
                httpRequest,
                httpResponse
        );

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException(
                        "Authenticated user could not be found."
                ));

        return new LoginResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getAgeCategory(),
                user.isEmailVerified()
        );
    }

    @GetMapping("/me")
    public LoginResponse getCurrentUser(Authentication authentication) {

        User user = userRepository.findByEmail(
                authentication.getName()
        ).orElseThrow(() -> new IllegalStateException(
                "Authenticated user could not be found."
        ));

        return new LoginResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getAgeCategory(),
                user.isEmailVerified()
        );
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(
        @org.springframework.web.bind.annotation.RequestParam String token
    ){
        emailVerificationService.verifyEmail(token);

        return ResponseEntity.ok(
                Map.of("message", "Email verified successfully. You can now log in.")
    );
}
}
