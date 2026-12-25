package com.cafe.auth;

import com.cafe.security.CurrentUser;
import com.cafe.system.AppSettings;
import com.cafe.users.User;
import com.cafe.users.UserDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    private final CurrentUser currentUser;
    private final AppSettings settings;

    public record Login(@NotBlank String username, @NotBlank String password) {
    }

    public record Refresh(@NotBlank String refreshToken) {
    }

    public record ChangePassword(@NotBlank String currentPassword,
                                 @NotBlank @Size(min = 8, max = 72) String newPassword) {
    }

    @PostMapping("/login")
    AuthService.Tokens login(@Valid @RequestBody Login request) {
        return auth.login(request.username(), request.password());
    }

    @PostMapping("/refresh")
    AuthService.Tokens refresh(@Valid @RequestBody Refresh request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout() {
        auth.logout(currentUser.get());
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody ChangePassword request) {
        auth.changePassword(currentUser.get(), request.currentPassword(), request.newPassword());
    }

    @GetMapping("/me")
    UserDto me() {
        User user = currentUser.get();
        return UserDto.from(user, settings.permissions(user));
    }
}
