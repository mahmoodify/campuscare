package com.campuscare.web;

import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.LoginResponse;
import com.campuscare.dto.Requests;
import com.campuscare.dto.UserDto;
import com.campuscare.service.AccountService;
import com.campuscare.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication", description = "Sign in and the signed-in user.")
@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService auth;
    private final AccountService account;

    public AuthController(AuthService auth, AccountService account) {
        this.auth = auth;
        this.account = account;
    }

    @Operation(summary = "Sign in",
            description = "Returns a JWT and the user profile. Send the token on every other call as `Authorization: Bearer <token>` (here: click **Authorize**). Wrong email or password: 401 `INVALID_CREDENTIALS`. Missing fields: 400 `VALIDATION_ERROR`.")
    @SecurityRequirements
    @PostMapping("/auth/login")
    public ApiResponse<LoginResponse> login(@RequestBody(required = false) Requests.Login request) {
        return ApiResponse.ok("Signed in successfully.", auth.login(request));
    }

    @Operation(summary = "Get the signed-in user",
            description = "Used by the app to restore a saved session.")
    @GetMapping("/me")
    public ApiResponse<UserDto> me() {
        return ApiResponse.ok("Profile retrieved successfully.", account.me());
    }

    @Operation(summary = "Register a push token",
            description = "Staff only. Stores the Expo push token (`ExponentPushToken[...]`) so the staff member gets a push message for every new report assigned to them. A wrong token format is 400 `VALIDATION_ERROR`.")
    @PutMapping("/me/push-token")
    public ApiResponse<Void> pushToken(@RequestBody(required = false) Requests.PushToken request) {
        account.registerPushToken(request);
        return ApiResponse.ok("Push token saved.", null);
    }
}
