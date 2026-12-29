package com.hamzaerfan.devaccess.service;

import java.util.Locale;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.hamzaerfan.devaccess.dto.LoginRequest;
import com.hamzaerfan.devaccess.dto.LoginResponse;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.repository.UserRepository;

@Service
public class LoginService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;

    public LoginService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository
    ) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
    }

    public LoginResponse login(LoginRequest request) {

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

        User user = userRepository.findByEmail(
                authentication.getName()
        ).orElseThrow(() -> new BadCredentialsException(
                "Invalid email or password."
        ));

        return new LoginResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getAgeCategory(),
                user.isEmailVerified()
        );
    }
}