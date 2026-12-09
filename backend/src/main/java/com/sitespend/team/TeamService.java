package com.sitespend.team;

import com.sitespend.auth.AuthDtos.LoginResponse;
import com.sitespend.auth.AuthService;
import com.sitespend.auth.AuthUser;
import com.sitespend.common.BusinessRuleException;
import com.sitespend.common.NotFoundException;
import com.sitespend.company.Company;
import com.sitespend.team.TeamDtos.AcceptInviteRequest;
import com.sitespend.team.TeamDtos.CreateInviteRequest;
import com.sitespend.team.TeamDtos.CreatedInvite;
import com.sitespend.team.TeamDtos.InvitePreview;
import com.sitespend.team.TeamDtos.Member;
import com.sitespend.team.TeamDtos.PendingInvite;
import com.sitespend.team.TeamDtos.Team;
import com.sitespend.user.Role;
import com.sitespend.user.User;
import com.sitespend.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamService {

    private static final Duration INVITE_TTL = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final InviteRepository invites;
    private final PasswordEncoder passwordEncoder;
    private final AuthService auth;

    public TeamService(UserRepository users, InviteRepository invites, PasswordEncoder passwordEncoder,
                       AuthService auth) {
        this.users = users;
        this.invites = invites;
        this.passwordEncoder = passwordEncoder;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public Team team(AuthUser caller) {
        var members = users.findByCompanyIdAndDeletedAtIsNullOrderByFullNameAsc(caller.companyId()).stream()
                .map(u -> new Member(u.getId(), u.getFullName(), u.getEmail(), u.getRole())).toList();
        var pending = invites.findByCompanyIdAndAcceptedAtIsNullOrderByCreatedAtDesc(caller.companyId()).stream()
                .filter(Invite::isUsable)
                .map(i -> new PendingInvite(i.getId(), i.getEmail(), i.getRole(), i.getInvitedBy().getFullName(),
                        i.getExpiresAt()))
                .toList();
        return new Team(members, pending);
    }

    @Transactional
    public CreatedInvite invite(CreateInviteRequest request, AuthUser caller) {
        if (request.role() == Role.OWNER) {
            throw new BusinessRuleException("Invite teammates as finance or site manager");
        }
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("This person already has a SiteSpend account");
        }
        User inviter = users.getReferenceById(caller.id());
        Company company = inviter.getCompany();
        String token = newToken();
        Invite invite = invites.save(new Invite(company, email, request.role(), hash(token), inviter,
                Instant.now().plus(INVITE_TTL)));
        return new CreatedInvite(invite.getId(), email, invite.getRole(), token, invite.getExpiresAt());
    }

    @Transactional
    public void revoke(Long inviteId, AuthUser caller) {
        Invite invite = invites.findByIdAndCompanyId(inviteId, caller.companyId())
                .orElseThrow(() -> new NotFoundException("Invite not found"));
        invites.delete(invite);
    }

    @Transactional(readOnly = true)
    public InvitePreview preview(String token) {
        Invite invite = usableInvite(token);
        return new InvitePreview(invite.getCompany().getName(), invite.getEmail(), invite.getRole(),
                invite.getInvitedBy().getFullName());
    }

    @Transactional
    public LoginResponse accept(AcceptInviteRequest request) {
        Invite invite = usableInvite(request.token());
        if (users.existsByEmailIgnoreCase(invite.getEmail())) {
            throw new BusinessRuleException("This person already has a SiteSpend account");
        }
        User user = users.save(new User(invite.getCompany(), invite.getEmail(),
                passwordEncoder.encode(request.password()), request.fullName().trim(), invite.getRole()));
        invite.markAccepted();
        return auth.session(user);
    }

    private Invite usableInvite(String token) {
        return invites.findByTokenHash(hash(token))
                .filter(Invite::isUsable)
                .orElseThrow(() -> new NotFoundException("This invite link is invalid or has expired"));
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
