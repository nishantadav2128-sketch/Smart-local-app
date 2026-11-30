package com.smartlocalservice.admin.service;

import com.smartlocalservice.admin.dto.AdminUserDto;
import com.smartlocalservice.admin.mapper.AdminMapper;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceCategoryRepository;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.report.domain.Report;
import com.smartlocalservice.report.domain.ReportStatus;
import com.smartlocalservice.report.dto.ReportResponse;
import com.smartlocalservice.report.repository.ReportRepository;
import com.smartlocalservice.report.service.ReportService;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import com.smartlocalservice.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Admin user management, report review, dismiss/reinstate (lld.md §3.8, §4.7). */
@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceListingRepository listingRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final ReportRepository reportRepository;
    private final BookingRepository bookingRepository;
    private final ReportService reportService;

    public AdminService(UserRepository userRepository,
                        ServiceProviderRepository providerRepository,
                        ServiceListingRepository listingRepository,
                        ServiceCategoryRepository categoryRepository,
                        ReportRepository reportRepository,
                        BookingRepository bookingRepository,
                        ReportService reportService) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.listingRepository = listingRepository;
        this.categoryRepository = categoryRepository;
        this.reportRepository = reportRepository;
        this.bookingRepository = bookingRepository;
        this.reportService = reportService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserDto> listUsers(String role, String status, String category,
                                                int page, int size) {
        if (category != null && !category.isBlank() && !categoryRepository.existsById(category)) {
            throw new BusinessException(ErrorCode.INVALID_CATEGORY, "Unknown service category");
        }

        Specification<User> spec = (root, query, cb) -> cb.conjunction();
        List<Specification<User>> parts = new ArrayList<>();
        if (role != null && !role.isBlank()) {
            parseRole(role);
            parts.add((root, query, cb) -> cb.equal(root.get("role"), role));
        }
        if (status != null && !status.isBlank()) {
            parseStatus(status);
            parts.add((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        // Category filter applies to providers only; ignored for explicit RECEIVER queries.
        boolean applyCategory = category != null && !category.isBlank()
                && !"RECEIVER".equalsIgnoreCase(role);
        if (applyCategory) {
            parts.add((root, query, cb) -> {
                var providerJoin = root.join("providerProfile", jakarta.persistence.criteria.JoinType.LEFT);
                return cb.equal(providerJoin.get("category"), category);
            });
        }
        for (Specification<User> part : parts) {
            spec = spec.and(part);
        }

        Page<AdminUserDto> result = userRepository
                .findAll(spec, PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(user -> AdminMapper.toAdminUserDto(user, findProviderProfile(user), reportRepository.countByTargetUserId(user.getId())));
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public UserDetail getUserDetail(Long userId) {
        User user = requireUser(userId);
        AdminUserDto base = AdminMapper.toAdminUserDto(user, findProviderProfile(user), reportRepository.countByTargetUserId(userId));
        long listingsCount = 0;
        long bookingsCount = 0;
        ServiceProvider provider = findProviderProfile(user);
        if (provider != null) {
            listingsCount = listingRepository.countByProviderIdAndActiveTrue(provider.getId());
            bookingsCount = bookingRepository.countByProviderId(provider.getId());
        }
        long openReports = reportRepository.countByTargetUserIdAndStatus(userId, ReportStatus.OPEN);
        return new UserDetail(base, listingsCount, bookingsCount, openReports);
    }

    @Transactional
    public Dismissed dismissUser(Long adminId, Long userId, String action, String reason) {
        User user = requireUser(userId);
        UserStatus newStatus = switch (action) {
            case "SUSPEND" -> UserStatus.SUSPENDED;
            case "BAN" -> UserStatus.BANNED;
            default -> throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "action must be SUSPEND or BAN");
        };
        user.setStatus(newStatus);
        userRepository.save(user);

        // hide listings from search (lld.md §4.7)
        ServiceProvider provider = findProviderProfile(user);
        if (provider != null) {
            listingRepository.deactivateAllByProviderId(provider.getId());
        }

        // resolve related OPEN reports
        User admin = userRepository.findById(adminId).orElse(null);
        for (Report report : reportRepository.findByTargetUserIdAndStatus(userId, ReportStatus.OPEN)) {
            report.setStatus(ReportStatus.RESOLVED);
            report.setResolutionNote(reason == null ? "User " + newStatus : reason);
            report.setResolvedBy(admin);
            report.setResolvedAt(Instant.now());
            reportRepository.save(report);
        }

        return new Dismissed(userId, newStatus.name(),
                "User " + newStatus.name().toLowerCase() + "; listings hidden and token revoked");
    }

    @Transactional
    public Dismissed reinstate(Long userId, String reason) {
        User user = requireUser(userId);
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
        return new Dismissed(userId, user.getStatus().name(), "User reinstated");
    }

    @Transactional
    public ReportReviewed resolveReport(Long adminId, Long reportId, String action, String note) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND, "Report not found"));
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "Admin not found"));

        switch (action) {
            case "NO_ACTION" -> {
                report.setStatus(ReportStatus.RESOLVED);
                report.setResolutionNote(note);
            }
            case "DISMISS_USER" -> {
                report.setStatus(ReportStatus.DISMISSED);
                report.setResolutionNote(note);
                dismissUser(adminId, report.getTargetUser().getId(), "SUSPEND",
                        note == null ? "Dismissed via report #" + reportId : note);
            }
            default -> throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "action must be NO_ACTION or DISMISS_USER");
        }
        report.setResolvedBy(admin);
        report.setResolvedAt(Instant.now());
        reportRepository.save(report);
        return new ReportReviewed(report.getId(), report.getStatus().name(), "Report resolved");
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> listReports(String status, int page, int size) {
        Page<ReportResponse> result;
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        if (status == null || status.isBlank()) {
            result = reportRepository.findAll(pageRequest).map(reportService::toDto);
        } else {
            ReportStatus parsed;
            try {
                parsed = ReportStatus.valueOf(status);
            } catch (IllegalArgumentException e) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Unknown report status: " + status);
            }
            result = reportRepository.findByStatus(parsed, pageRequest).map(reportService::toDto);
        }
        return PageResponse.from(result);
    }

    private ServiceProvider findProviderProfile(User user) {
        return user.getRole() == Role.PROVIDER
                ? providerRepository.findByUserId(user.getId()).orElse(null)
                : null;
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "User not found"));
    }

    private void parseRole(String role) {
        try {
            Role.valueOf(role);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Unknown role: " + role);
        }
    }

    private void parseStatus(String status) {
        try {
            UserStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Unknown status: " + status);
        }
    }

    public record UserDetail(AdminUserDto user, long listingsCount, long bookingsCount, long openReports) {
    }

    public record Dismissed(Long userId, String status, String message) {
    }

    public record ReportReviewed(Long reportId, String status, String message) {
    }
}
