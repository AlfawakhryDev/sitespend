package com.sitespend.auth;

import com.sitespend.auth.AuthDtos.LoginResponse;
import com.sitespend.auth.AuthDtos.SignupRequest;
import com.sitespend.auth.AuthDtos.UserView;
import com.sitespend.common.BusinessRuleException;
import com.sitespend.company.Company;
import com.sitespend.company.CompanyRepository;
import com.sitespend.user.Role;
import com.sitespend.user.User;
import com.sitespend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository users;
    private final CompanyRepository companies;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, CompanyRepository companies, PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.users = users;
        this.companies = companies;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String email, String password) {
        User user = users.findByEmailIgnoreCase(email.trim())
                .filter(u -> !u.isDeleted() && passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return session(user);
    }

    /** Creates a new company with the caller as its owner. */
    @Transactional
    public LoginResponse signup(SignupRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("An account with this email already exists");
        }
        Company company = companies.save(new Company(request.companyName().trim(), false));
        User owner = users.save(new User(company, email, passwordEncoder.encode(request.password()),
                request.fullName().trim(), Role.OWNER));
        return session(owner);
    }

    @Transactional(readOnly = true)
    public UserView me(AuthUser caller) {
        return view(users.findById(caller.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found")));
    }

    /** App Store guideline 5.1.1(v): people can delete their account from inside the app. */
    @Transactional
    public void deleteAccount(AuthUser caller) {
        User user = users.findById(caller.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
        if (user.getCompany().isDemo()) {
            throw new BusinessRuleException("The shared demo accounts can't be deleted");
        }
        byte[] random = new byte[32];
        new java.security.SecureRandom().nextBytes(random);
        user.anonymize(passwordEncoder.encode(java.util.HexFormat.of().formatHex(random)));
    }

    public LoginResponse session(User user) {
        return new LoginResponse(jwtService.issue(user), view(user));
    }

    static UserView view(User user) {
        Company company = user.getCompany();
        return new UserView(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), company.getId(),
                company.getName(), company.isDemo());
    }
}
