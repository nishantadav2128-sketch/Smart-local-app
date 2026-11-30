package com.smartlocalservice.common.security;

import com.smartlocalservice.user.domain.Role;

public record UserPrincipal(Long id, String email, Role role) {
}
