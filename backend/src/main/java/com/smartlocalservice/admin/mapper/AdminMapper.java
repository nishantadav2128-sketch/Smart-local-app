package com.smartlocalservice.admin.mapper;

import com.smartlocalservice.admin.dto.AdminUserDto;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;

/** Manual mapper (lld.md §5.3). */
public class AdminMapper {

    private AdminMapper() {
    }

    public static AdminUserDto toAdminUserDto(User user, ServiceProvider providerProfile, long reportsReceived) {
        String category = null;
        Integer jobCount = null;
        java.math.BigDecimal ratingAvg = null;
        if (user.getRole() == Role.PROVIDER && providerProfile != null) {
            category = providerProfile.getCategory();
            jobCount = providerProfile.getJobCount();
            ratingAvg = providerProfile.getRatingAvg();
        }
        return new AdminUserDto(user.getId(), user.getName(), user.getEmail(),
                user.getRole().name(), user.getStatus().name(), category, user.getCreatedAt(),
                jobCount, ratingAvg, reportsReceived);
    }
}
