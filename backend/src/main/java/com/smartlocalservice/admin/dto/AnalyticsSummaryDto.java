package com.smartlocalservice.admin.dto;

import java.math.BigDecimal;
import java.util.List;

/** lld.md §3.8 analytics summary shape. */
public record AnalyticsSummaryDto(long totalProviders, long activeProviders, long suspendedProviders,
                                  long bannedProviders, long totalReceivers, long activeReceivers,
                                  long totalListings, long totalBookings, long pendingBookings,
                                  long acceptedBookings, long rejectedBookings, long cancelledBookings,
                                  long completedBookings, BigDecimal avgRating, long openReports,
                                  long newUsersLast7Days, List<CategoryStat> topCategories) {

    public record CategoryStat(String category, long listings) {
    }
}
