package com.smartlocalservice.auth.service;

import com.smartlocalservice.auth.domain.OtpPurpose;
import com.smartlocalservice.auth.domain.OtpVerification;
import com.smartlocalservice.auth.dto.ForgotPasswordRequest;
import com.smartlocalservice.auth.dto.LoginRequest;
import com.smartlocalservice.auth.dto.LoginResponse;
import com.smartlocalservice.auth.dto.RegisterRequest;
import com.smartlocalservice.auth.dto.ResetPasswordRequest;
import com.smartlocalservice.auth.dto.VerifyOtpRequest;
import com.smartlocalservice.auth.mapper.UserMapper;
import com.smartlocalservice.auth.repository.OtpVerificationRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.common.security.JwtService;
import com.smartlocalservice.common.security.LoginThrottleService;
import com.smartlocalservice.notification.service.MailService;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceCategoryRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.receiver.repository.ServiceReceiverRepository;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import com.smartlocalservice.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceReceiverRepository receiverRepository;
    private final OtpVerificationRepository otpRepository;
    private final OtpService otpService;
    private final MailService mailService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginThrottleService loginThrottle;
    private final ServiceCategoryRepository categoryRepository;

    public AuthService(UserRepository userRepository,
                       ServiceProviderRepository providerRepository,
                       ServiceReceiverRepository receiverRepository,
                       OtpVerificationRepository otpRepository,
                       OtpService otpService,
                       MailService mailService,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       LoginThrottleService loginThrottle,
                       ServiceCategoryRepository categoryRepository) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.receiverRepository = receiverRepository;
        this.otpRepository = otpRepository;
        this.otpService = otpService;
        this.mailService = mailService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginThrottle = loginThrottle;
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public User register(RegisterRequest request) {
        Role role = Role.valueOf(request.getRole());
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED, "Email is already registered");
        }

        ServiceProvider providerProfile = null;
        ServiceReceiver receiverProfile = null;

        if (role == Role.PROVIDER) {
            if (request.getCategory() == null || request.getLatitude() == null || request.getLongitude() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                        "category, latitude and longitude are required for PROVIDER registration");
            }
            if (!categoryRepository.existsById(request.getCategory())) {
                throw new BusinessException(ErrorCode.INVALID_CATEGORY, "Unknown service category");
            }
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(role);
        user.setStatus(UserStatus.PENDING);
        user = userRepository.save(user);

        if (role == Role.PROVIDER) {
            providerProfile = new ServiceProvider();
            providerProfile.setUser(user);
            providerProfile.setCategory(request.getCategory());
            providerProfile.setLatitude(request.getLatitude());
            providerProfile.setLongitude(request.getLongitude());
            providerProfile.setAddress(request.getAddress());
            providerRepository.save(providerProfile);
        } else {
            receiverProfile = new ServiceReceiver();
            receiverProfile.setUser(user);
            receiverRepository.save(receiverProfile);
        }

        String code = otpService.issue(user.getEmail(), OtpPurpose.REGISTER);
        mailService.sendOtpEmail(user.getEmail(), code, "registration");
        return user;
    }

    @Transactional
    /** Re-issues the OTP for an email (60 s cooldown enforced by OtpService). */
    public void resendOtp(String email, String purpose) {
        if ("PASSWORD_RESET".equals(purpose)) {
            ForgotPasswordRequest req = new ForgotPasswordRequest();
            req.setEmail(email);
            forgotPassword(req);
            return;
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND,
                        "No account found for this email"));
        if (user.getStatus() != UserStatus.PENDING) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "Account is already verified; please log in");
        }
        String code = otpService.issue(email, OtpPurpose.REGISTER);
        mailService.sendOtpEmail(email, code, "registration");
    }
    @Transactional
    public void verifyRegistration(VerifyOtpRequest request) {
        OtpVerification record = otpService.verify(request.getEmail(), request.getPurpose(), request.getOtp());
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "User not found"));
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
        otpService.markConsumed(record);
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmail();
        if (loginThrottle.isLocked(email)) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS,
                    "Too many failed attempts; try again in 15 minutes");
        }

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            loginThrottle.onFailure(email);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "Invalid email or password");
        }
        if (user.getStatus() == UserStatus.PENDING) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED, "Please verify your email with the OTP first");
        }
        if (user.getStatus() == UserStatus.SUSPENDED || user.getStatus() == UserStatus.BANNED) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISMISSED, "This account has been dismissed by an admin");
        }

        loginThrottle.onSuccess(email);
        String category = user.getRole() == Role.PROVIDER
                ? providerRepository.findByUserId(user.getId()).map(ServiceProvider::getCategory).orElse(null)
                : null;
        String token = jwtService.createToken(user.getId(), user.getEmail(), user.getRole().name());
        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds(),
                UserMapper.toLoginUserInfo(user, category));
    }

    /** Always 200 for unknown emails (anti-enumeration, lld.md §9.3). */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmail(request.getEmail()).ifPresent(user -> {
            String code = otpService.issue(user.getEmail(), OtpPurpose.PASSWORD_RESET);
            mailService.sendOtpEmail(user.getEmail(), code, "password reset");
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "User not found"));

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }
}
