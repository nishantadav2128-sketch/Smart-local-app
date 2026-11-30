package com.smartlocalservice.report.repository;

import com.smartlocalservice.report.domain.Report;
import com.smartlocalservice.report.domain.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    long countByStatus(ReportStatus status);

    @EntityGraph(attributePaths = {"reporter", "targetUser"})
    Page<Report> findByStatus(ReportStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"reporter", "targetUser"})
    Page<Report> findAll(Pageable pageable);

    Page<Report> findByReporterId(Long reporterId, Pageable pageable);

    long countByTargetUserIdAndStatus(Long targetUserId, ReportStatus status);

    long countByTargetUserId(Long targetUserId);

    java.util.List<Report> findByTargetUserIdAndStatus(Long targetUserId, ReportStatus status);
}
