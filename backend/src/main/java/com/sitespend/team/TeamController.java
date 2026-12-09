package com.sitespend.team;

import com.sitespend.auth.AuthDtos.LoginResponse;
import com.sitespend.auth.AuthUser;
import com.sitespend.common.ClientIp;
import com.sitespend.common.RateLimiter;
import com.sitespend.team.TeamDtos.AcceptInviteRequest;
import com.sitespend.team.TeamDtos.CreateInviteRequest;
import com.sitespend.team.TeamDtos.CreatedInvite;
import com.sitespend.team.TeamDtos.InvitePreview;
import com.sitespend.team.TeamDtos.Team;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TeamController {

    private final TeamService team;
    private final RateLimiter limiter;

    public TeamController(TeamService team, RateLimiter limiter) {
        this.team = team;
        this.limiter = limiter;
    }

    @GetMapping("/api/team")
    public Team team(@AuthenticationPrincipal AuthUser caller) {
        return team.team(caller);
    }

    @PostMapping("/api/team/invites")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public CreatedInvite invite(@Valid @RequestBody CreateInviteRequest request,
                                @AuthenticationPrincipal AuthUser caller) {
        limiter.check("invite:company:" + caller.companyId(), 30, Duration.ofDays(1));
        return team.invite(request, caller);
    }

    @DeleteMapping("/api/team/invites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('OWNER')")
    public void revoke(@PathVariable Long id, @AuthenticationPrincipal AuthUser caller) {
        team.revoke(id, caller);
    }

    /** Public: shows who invited you before you create an account. */
    @GetMapping("/api/invites/preview")
    public InvitePreview preview(@RequestParam String token, HttpServletRequest http) {
        limiter.check("invite-preview:ip:" + ClientIp.of(http), 60, Duration.ofMinutes(15));
        return team.preview(token);
    }

    /** Public: creates the invited account and signs it in. */
    @PostMapping("/api/invites/accept")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse accept(@Valid @RequestBody AcceptInviteRequest request, HttpServletRequest http) {
        limiter.check("invite-accept:ip:" + ClientIp.of(http), 20, Duration.ofMinutes(15));
        return team.accept(request);
    }
}
