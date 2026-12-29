package com.hamzaerfan.devaccess.dto;

public class RegisterResponse {

    private Long id;
    private String fullName;
    private String email;
    private String ageCategory;
    private boolean emailVerified;

    public RegisterResponse(
            Long id,
            String fullName,
            String email,
            String ageCategory,
            boolean emailVerified
    ) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.ageCategory = ageCategory;
        this.emailVerified = emailVerified;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getAgeCategory() {
        return ageCategory;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }
}