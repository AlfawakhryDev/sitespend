package com.sitespend.auth;

import com.sitespend.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record SignupRequest(
            @NotBlank @Size(max = 160) String companyName,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 10, max = 128, message = "must be at least 10 characters") String password) {
    }

    public record UserView(Long id, String email, String fullName, Role role, Long companyId, String companyName,
                           boolean demoCompany) {
    }

    public record LoginResponse(String token, UserView user) {
    }
}
