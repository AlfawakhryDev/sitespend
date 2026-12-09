package com.sitespend.auth;

import com.sitespend.auth.AuthDtos.LoginRequest;
import com.sitespend.auth.AuthDtos.LoginResponse;
import com.sitespend.auth.AuthDtos.SignupRequest;
import com.sitespend.auth.AuthDtos.UserView;
import com.sitespend.common.ClientIp;
import com.sitespend.common.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final RateLimiter limiter;

    public AuthController(AuthService auth, RateLimiter limiter) {
        this.auth = auth;
        this.limiter = limiter;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        limiter.check("login:ip:" + ClientIp.of(http), 30, Duration.ofMinutes(15));
        limiter.check("login:email:" + request.email().trim().toLowerCase(), 10, Duration.ofMinutes(15));
        return auth.login(request.email(), request.password());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse signup(@Valid @RequestBody SignupRequest request, HttpServletRequest http) {
        limiter.check("signup:ip:" + ClientIp.of(http), 5, Duration.ofHours(1));
        return auth.signup(request);
    }

    @DeleteMapping("/account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal AuthUser user) {
        auth.deleteAccount(user);
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal AuthUser user) {
        return auth.me(user);
    }
}
