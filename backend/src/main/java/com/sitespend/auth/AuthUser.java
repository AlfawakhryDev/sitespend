package com.sitespend.auth;

import com.sitespend.user.Role;

/** The authenticated caller, read from the JWT on each request. Every query is scoped to companyId. */
public record AuthUser(Long id, Long companyId, String email, String fullName, Role role) {
}
