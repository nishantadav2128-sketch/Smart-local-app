package com.smartlocalservice.auth.controller;

import com.smartlocalservice.auth.dto.AuthResponse;
import com.smartlocalservice.auth.dto.ForgotPasswordRequest;
import com.smartlocalservice.auth.dto.LoginRequest;
import com.smartlocalservice.auth.dto.LoginResponse;
import com.smartlocalservice.auth.dto.RegisterRequest;
import com.smartlocalservice.auth.dto.ResendOtpRequest;
import com.smartlocalservice.auth.dto.ResetPasswordRequest;
import com.smartlocalservice.auth.dto.VerifyOtpRequest;
import com.smartlocalservice.auth.mapper.UserMapper;
import com.smartlocalservice.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** lld.md §3.2 — public auth endpoints. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        var user = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UserMapper.toAuthResponse(user, "Verification OTP sent to your email"));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<Void> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        authService.verifyRegistration(request);
        return ResponseEntity.ok().build();
    }

    /** Re-send the verification code (lld.md §6.3 60 s cooldown applies). */
    @PostMapping("/resend-otp")
    public ResponseEntity<AuthResponse> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        authService.resendOtp(request.getEmail(), request.getPurpose());
        return ResponseEntity.ok(new AuthResponse(null, request.getEmail(), null,
                "A new code has been sent to your email"));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<AuthResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(new AuthResponse(null, request.getEmail(), null,
                "Password reset OTP sent to your email"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<AuthResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(new AuthResponse(null, request.getEmail(), null,
                "Password reset successful. You can now login."));
    }
}
