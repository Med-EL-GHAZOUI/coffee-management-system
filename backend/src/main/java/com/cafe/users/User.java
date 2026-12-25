package com.cafe.users;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {
    @Id
    @GeneratedValue
    private UUID id;
    private String fullName;
    private String username;
    private String passwordHash;
    private boolean active = true;
    private boolean deleted;
    private String deletedUsername;
    private int sessionEpoch;
    private int failedLogins;
    private Instant lockedUntil;
    private Instant createdAt = Instant.now();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    public Set<String> roleNames() {
        return roles.stream().map(Role::getName).collect(Collectors.toCollection(TreeSet::new));
    }

    public Set<String> permissionNames() {
        return roles.stream().flatMap(r -> r.getPermissions().stream())
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
