package com.smartlocalservice.report.service;

import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.report.domain.Report;
import com.smartlocalservice.report.domain.ReportStatus;
import com.smartlocalservice.report.dto.ReportRequest;
import com.smartlocalservice.report.dto.ReportResponse;
import com.smartlocalservice.report.repository.ReportRepository;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Report submission + own-report listing (lld.md §3.6). */
@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;

    public ReportService(ReportRepository reportRepository, UserRepository userRepository) {
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ReportSubmitted submit(Long reporterUserId, ReportRequest request) {
        if (request.getTargetUserId().equals(reporterUserId)) {
            throw new BusinessException(ErrorCode.CANNOT_REPORT_SELF, "You cannot report yourself");
        }
        User reporter = userRepository.findById(reporterUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "User not found"));
        User target = userRepository.findById(request.getTargetUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "Target user not found"));

        Report report = new Report();
        report.setReporter(reporter);
        report.setTargetUser(target);
        report.setReason(request.getReason());
        report = reportRepository.save(report);
        return new ReportSubmitted(report.getId(), report.getStatus().name(),
                "Report submitted. Admin will review.");
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> listOwn(Long reporterUserId, int page, int size) {
        var result = reportRepository.findByReporterId(reporterUserId,
                        PageRequest.of(page, Math.min(size, 100)))
                .map(this::toDto);
        return PageResponse.from(result);
    }

    public ReportResponse toDto(Report report) {
        return new ReportResponse(report.getId(), report.getReporter().getName(),
                report.getTargetUser().getId(), report.getTargetUser().getName(),
                report.getTargetUser().getRole().name(), report.getReason(),
                report.getStatus().name(), report.getResolutionNote(), report.getCreatedAt());
    }

    public record ReportSubmitted(Long reportId, String status, String message) {
    }
}
