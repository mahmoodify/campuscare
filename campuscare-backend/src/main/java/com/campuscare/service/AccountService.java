package com.campuscare.service;

import com.campuscare.domain.AppUser;
import com.campuscare.dto.Requests;
import com.campuscare.dto.UserDto;
import com.campuscare.repository.UserRepository;
import com.campuscare.security.CurrentUser;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final Pattern EXPO_TOKEN = Pattern.compile("^Expo(nent)?PushToken\\[[^\\]\\s]{1,150}\\]$");

    private final CurrentUser currentUser;
    private final UserRepository users;

    public AccountService(CurrentUser currentUser, UserRepository users) {
        this.currentUser = currentUser;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public UserDto me() {
        return UserDto.from(currentUser.require());
    }

    /** FR-07: remembers the Expo push token of the signed-in person's phone. */
    @Transactional
    public void registerPushToken(Requests.PushToken request) {
        AppUser user = currentUser.require();
        String token = request == null || request.token() == null ? "" : request.token().trim();
        if (!EXPO_TOKEN.matcher(token).matches()) {
            throw ApiException.validation("token", "Enter a valid Expo push token.");
        }
        user.setPushToken(token);
        users.save(user);
    }
}
