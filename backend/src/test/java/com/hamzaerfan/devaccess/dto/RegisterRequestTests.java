package com.hamzaerfan.devaccess.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Set;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RegisterRequestTests {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private RegisterRequest createRequest(String password) {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setDateOfBirth(LocalDate.now().minusYears(20));
        request.setPassword(password);
        return request;
    }

    @Test
    void acceptsMinimumLengthPassword() {
        assertTrue(validator.validate(
                createRequest("Abcdefgh1234")
        ).isEmpty());
    }

    @Test
    void acceptsPasswordAt72ByteLimit() {
        assertTrue(validator.validate(
                createRequest("A".repeat(72))
        ).isEmpty());
    }

    @Test
    void rejectsPasswordExceeding72AsciiBytes() {
        assertFalse(validator.validate(
                createRequest("A".repeat(73))
        ).isEmpty());
    }

    @Test
    void rejectsUnicodePasswordExceeding72Utf8Bytes() {
        assertFalse(validator.validate(
                createRequest("é".repeat(37))
        ).isEmpty());
    }

    @Test
    void acceptsUnicodePasswordWithin72Utf8Bytes() {
        assertTrue(validator.validate(
                createRequest("é".repeat(12))
        ).isEmpty());
    }
}
