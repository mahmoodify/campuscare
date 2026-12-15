package com.campuscare.service;

import com.campuscare.domain.AppUser;
import com.campuscare.dto.FieldIssue;
import com.campuscare.dto.LoginResponse;
import com.campuscare.dto.Requests;
import com.campuscare.dto.UserDto;
import com.campuscare.repository.UserRepository;
import com.campuscare.security.JwtService;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    /** Compared against when the email is unknown, so a wrong email and a wrong password take the same time. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    @Transactional(readOnly = true)
    public LoginResponse login(Requests.Login request) {
        String email = request == null || request.email() == null ? "" : request.email().trim();
        String password = request == null || request.password() == null ? "" : request.password();

        List<FieldIssue> issues = new ArrayList<>();
        if (!EMAIL.matcher(email).matches()) issues.add(new FieldIssue("email", "Enter a valid email address."));
        if (password.isEmpty()) issues.add(new FieldIssue("password", "Enter your password."));
        if (!issues.isEmpty()) throw ApiException.validation(issues);

        AppUser user = users.findByEmailIgnoreCase(email).orElse(null);
        boolean passwordMatches = encoder.matches(password, user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !passwordMatches) throw ApiException.invalidCredentials();

        return new LoginResponse(jwt.issue(user), UserDto.from(user));
    }
}
