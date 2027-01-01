package com.hamzaerfan.devaccess.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.ConstraintViolation;

class ScanRequestValidationTests {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    void acceptsUrlAtMaximumSupportedLength() {
        ScanRequest request = new ScanRequest();
        request.setUrl("https://" + "a".repeat(2048 - "https://".length()));

        Set<ConstraintViolation<ScanRequest>> violations =
                validator.validate(request);

        assertTrue(violations.isEmpty());
        assertEquals(2048, request.getUrl().length());
    }

    @Test
    void rejectsUrlLongerThanDatabaseColumn() {
        ScanRequest request = new ScanRequest();
        request.setUrl("https://" + "a".repeat(2049 - "https://".length()));

        Set<ConstraintViolation<ScanRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("url")));
    }
}
