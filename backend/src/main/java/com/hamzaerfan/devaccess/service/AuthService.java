package com.hamzaerfan.devaccess.service;

import java.time.LocalDate;
import java.time.Period;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hamzaerfan.devaccess.dto.RegisterRequest;
import com.hamzaerfan.devaccess.dto.RegisterResponse;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EmailVerificationService emailVerificationService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailVerificationService = emailVerificationService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {

        LocalDate today = LocalDate.now();
        LocalDate dateOfBirth = request.getDateOfBirth();

        if (dateOfBirth == null || !dateOfBirth.isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please provide a valid date of birth."
            );
        }

        int age = Period.between(dateOfBirth, today).getYears();

        if (age < 18) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "DevAccess is available only to individuals aged 18 or older."
            );
        }

        if (age > 120) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please provide a valid date of birth."
            );
        }

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists."
            );
        }

        String ageCategory = "18+";

        User user = new User();

        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setAgeCategory(ageCategory);
        user.setEmailVerified(false);
        user.setEnabled(true);
        user.setCreatedAt(java.time.Instant.now());

        User savedUser = userRepository.save(user);
        emailVerificationService.createVerificationToken(savedUser);

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getAgeCategory(),
                savedUser.isEmailVerified()
        );
    }
}