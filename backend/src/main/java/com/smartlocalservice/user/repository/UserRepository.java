package com.smartlocalservice.user.repository;

import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRole(Role role);

    long countByRoleAndStatus(Role role, UserStatus status);

    long countByCreatedAtAfter(Instant instant);
}
