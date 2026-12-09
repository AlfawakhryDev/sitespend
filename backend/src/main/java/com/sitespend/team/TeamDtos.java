package com.sitespend.team;

import com.sitespend.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class TeamDtos {

    private TeamDtos() {
    }

    public record CreateInviteRequest(@NotBlank @Email @Size(max = 255) String email, @NotNull Role role) {
    }

    /** The raw token is returned exactly once, to the owner who created the invite. */
    public record CreatedInvite(Long id, String email, Role role, String token, Instant expiresAt) {
    }

    public record Member(Long id, String fullName, String email, Role role) {
    }

    public record PendingInvite(Long id, String email, Role role, String invitedBy, Instant expiresAt) {
    }

    public record Team(List<Member> members, List<PendingInvite> invites) {
    }

    public record InvitePreview(String companyName, String email, Role role, String invitedBy) {
    }

    public record AcceptInviteRequest(
            @NotBlank String token,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Size(min = 10, max = 128, message = "must be at least 10 characters") String password) {
    }
}
