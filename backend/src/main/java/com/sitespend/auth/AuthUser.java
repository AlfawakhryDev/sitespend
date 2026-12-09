package com.sitespend.auth;

import com.sitespend.user.Role;

/** The authenticated caller, read from the JWT on each request. */
public record AuthUser(Long id, String email, String fullName, Role role) {
}
