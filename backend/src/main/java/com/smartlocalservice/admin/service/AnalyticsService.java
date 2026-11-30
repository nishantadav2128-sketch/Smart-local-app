package com.smartlocalservice.admin.service;

import com.smartlocalservice.booking.domain.BookingStatus;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.rating.repository.RatingRepository;
import com.smartlocalservice.report.domain.ReportStatus;
import com.smartlocalservice.report.repository.ReportRepository;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.UserStatus;
import com.smartlocalservice.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** lld.md §3.8 analytics summary. */
@Service
public class AnalyticsService {

    private final UserRepository userRepository;
    private final ServiceListingRepository listingRepository;
    private final BookingRepository bookingRepository;
    private final RatingRepository ratingRepository;
    private final ReportRepository reportRepository;

    public AnalyticsService(UserRepository userRepository,
                            ServiceListingRepository listingRepository,
                            BookingRepository bookingRepository,
                            RatingRepository ratingRepository,
                            ReportRepository reportRepository) {
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
        this.bookingRepository = bookingRepository;
        this.ratingRepository = ratingRepository;
        this.reportRepository = reportRepository;
    }

    @Transactional(readOnly = true)
    public com.smartlocalservice.admin.dto.AnalyticsSummaryDto summary() {
        long totalProviders = userRepository.countByRole(Role.PROVIDER);
        long activeProviders = userRepository.countByRoleAndStatus(Role.PROVIDER, UserStatus.ACTIVE);
        long suspendedProviders = userRepository.countByRoleAndStatus(Role.PROVIDER, UserStatus.SUSPENDED);
        long bannedProviders = userRepository.countByRoleAndStatus(Role.PROVIDER, UserStatus.BANNED);
        long totalReceivers = userRepository.countByRole(Role.RECEIVER);
        long activeReceivers = userRepository.countByRoleAndStatus(Role.RECEIVER, UserStatus.ACTIVE);

        long totalBookings = bookingRepository.count();
        var topCategories = listingRepository.countGroupedByCategory().stream()
                .limit(5)
                .map(c -> new com.smartlocalservice.admin.dto.AnalyticsSummaryDto.CategoryStat(
                        c.getCategory(), c.getListings()))
                .toList();

        return new com.smartlocalservice.admin.dto.AnalyticsSummaryDto(
                totalProviders, activeProviders, suspendedProviders, bannedProviders,
                totalReceivers, activeReceivers,
                listingRepository.count(), totalBookings,
                bookingRepository.countByStatus(BookingStatus.PENDING),
                bookingRepository.countByStatus(BookingStatus.ACCEPTED),
                bookingRepository.countByStatus(BookingStatus.REJECTED),
                bookingRepository.countByStatus(BookingStatus.CANCELLED),
                bookingRepository.countByStatus(BookingStatus.COMPLETED),
                BigDecimal.valueOf(ratingRepository.averageAllStars()).setScale(1,
                        java.math.RoundingMode.HALF_UP),
                reportRepository.countByStatus(ReportStatus.OPEN),
                userRepository.countByCreatedAtAfter(Instant.now().minus(java.time.Duration.ofDays(7))),
                topCategories);
    }

    @Transactional(readOnly = true)
    public List<BookingTrendItem> bookingsTrend(java.time.LocalDate from, java.time.LocalDate to) {
        String sql = """
                SELECT CAST(requested_at AS date) AS day, status, COUNT(*) AS cnt
                FROM bookings
                WHERE requested_at >= :from AND requested_at < :toExclusive
                GROUP BY 1, 2
                ORDER BY 1 ASC
                """;
        List<Object[]> rows = entityManager.createNativeQuery(sql)
                .setParameter("from", java.sql.Date.valueOf(from))
                .setParameter("toExclusive", java.sql.Date.valueOf(to.plusDays(1)))
                .getResultList();
        return rows.stream()
                .map(row -> new BookingTrendItem(row[0].toString(), (String) row[1],
                        ((Number) row[2]).longValue()))
                .toList();
    }

    public record BookingTrendItem(String date, String status, long count) {
    }

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
}
