package com.smartlocalservice.auth.mapper;

import com.smartlocalservice.auth.dto.AuthResponse;
import com.smartlocalservice.auth.dto.LoginResponse;
import com.smartlocalservice.user.domain.User;

/** Manual mapper (acceptable per lld.md §5.3 for small mappers). */
public class UserMapper {

    private UserMapper() {
    }

    public static AuthResponse toAuthResponse(User user, String message) {
        return new AuthResponse(user.getId(), user.getEmail(), user.getStatus().name(), message);
    }

    public static LoginResponse.UserInfo toLoginUserInfo(User user, String category) {
        return new LoginResponse.UserInfo(user.getId(), user.getName(), user.getEmail(),
                user.getRole().name(), user.getStatus().name(), user.getPhotoPath(), category);
    }
}
