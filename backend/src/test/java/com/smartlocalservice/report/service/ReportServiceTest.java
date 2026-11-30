package com.smartlocalservice.report.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.report.domain.Report;
import com.smartlocalservice.report.domain.ReportStatus;
import com.smartlocalservice.report.dto.ReportRequest;
import com.smartlocalservice.report.dto.ReportResponse;
import com.smartlocalservice.report.repository.ReportRepository;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import com.smartlocalservice.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportServiceTest {

    @Mock private ReportRepository reportRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks private ReportService reportService;

    private User reporter;
    private User target;

    @BeforeEach
    void setUp() {
        reporter = new User();
        reporter.setId(1L);
        reporter.setName("Reporter");
        reporter.setEmail("reporter@test.com");
        reporter.setRole(Role.RECEIVER);
        reporter.setStatus(UserStatus.ACTIVE);

        target = new User();
        target.setId(2L);
        target.setName("Target");
        target.setEmail("target@test.com");
        target.setRole(Role.PROVIDER);
        target.setStatus(UserStatus.ACTIVE);
    }

    @Test
    void submitReport_succeeds() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(reporter));
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(reportRepository.save(any(Report.class))).thenAnswer(inv -> inv.getArgument(0));

        ReportRequest req = new ReportRequest();
        req.setTargetUserId(2L);
        req.setReason("Bad behavior");

        var result = reportService.submit(1L, req);

        assertThat(result.status()).isEqualTo("OPEN");
        verify(reportRepository).save(any(Report.class));
    }

    @Test
    void submitReport_selfReport_throws() {
        ReportRequest req = new ReportRequest();
        req.setTargetUserId(1L);
        req.setReason("Self report");

        assertThatThrownBy(() -> reportService.submit(1L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("CANNOT_REPORT_SELF"));
    }

    @Test
    void submitReport_reporterNotFound_throws() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ReportRequest req = new ReportRequest();
        req.setTargetUserId(2L);
        req.setReason("Bad");

        assertThatThrownBy(() -> reportService.submit(999L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void submitReport_targetNotFound_throws() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(reporter));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ReportRequest req = new ReportRequest();
        req.setTargetUserId(999L);
        req.setReason("Bad");

        assertThatThrownBy(() -> reportService.submit(1L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void listOwn_returnsPage() {
        Report report = new Report();
        report.setReporter(reporter);
        report.setTargetUser(target);
        report.setReason("Bad");
        report.setStatus(ReportStatus.OPEN);

        Page<Report> page = new PageImpl<>(List.of(report));
        when(reportRepository.findByReporterId(1L, PageRequest.of(0, 20))).thenReturn(page);

        var result = reportService.listOwn(1L, 0, 20);

        assertThat(result.items()).hasSize(1);
    }
}
