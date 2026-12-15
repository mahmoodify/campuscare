package com.campuscare.security;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.Role;
import com.campuscare.repository.UserRepository;
import com.campuscare.service.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** The signed-in user, loaded from the database on every request so a deleted account stops working at once. */
@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public AppUser require() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwt)) throw ApiException.unauthorized();
        String subject = jwt.getToken().getSubject();
        long id;
        try {
            id = Long.parseLong(subject);
        } catch (NumberFormatException e) {
            throw ApiException.unauthorized();
        }
        return users.findById(id).orElseThrow(ApiException::unauthorized);
    }

    /** Returns the user when the role is one of the allowed ones, otherwise 403. */
    public AppUser requireAnyRole(Role... allowed) {
        AppUser user = require();
        for (Role role : allowed) {
            if (user.getRole() == role) return user;
        }
        throw ApiException.forbidden();
    }
}
