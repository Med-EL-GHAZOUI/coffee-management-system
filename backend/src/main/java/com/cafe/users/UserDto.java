package com.cafe.users;

import java.util.Set;
import java.util.UUID;

public record UserDto(UUID id, String fullName, String username, boolean active,
                      Set<String> roles, Set<String> permissions) {
    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getUsername(), u.isActive(),
                u.roleNames(), u.permissionNames());
    }
}
