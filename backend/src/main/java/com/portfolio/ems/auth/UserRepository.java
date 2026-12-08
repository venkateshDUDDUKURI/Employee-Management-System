package com.portfolio.ems.auth;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    @Override
    @EntityGraph(attributePaths = "employee")
    Optional<UserAccount> findById(Long id);

    @EntityGraph(attributePaths = "employee")
    Optional<UserAccount> findByEmail(String email);

    @Query("select u.passwordHash from UserAccount u where u.email = :email")
    Optional<String> findPasswordHash(String email);

    Optional<UserAccount> findByEmployeeId(long employeeId);

    @Override
    @EntityGraph(attributePaths = "employee")
    Page<UserAccount> findAll(Pageable pageable);

    boolean existsByEmail(String email);
    boolean existsByRoleAndEnabledTrue(Role role);
    long countByRoleAndEnabledTrue(Role role);
}
