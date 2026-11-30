package com.smartlocalservice.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Body for POST /api/auth/resend-otp. */
public class ResendOtpRequest {

    @NotBlank
    @Email
    private String email;

    /** REGISTER or PASSWORD_RESET */
    @NotBlank
    private String purpose;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }
}
