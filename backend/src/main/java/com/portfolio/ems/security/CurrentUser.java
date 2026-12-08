package com.portfolio.ems.security;

import com.portfolio.ems.auth.Role;

public record CurrentUser(long id, String email, Role role, Long employeeId, boolean mustChangePassword) {}
