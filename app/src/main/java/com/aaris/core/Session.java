package com.aaris.core;

import com.aaris.data.entity.User;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** In-memory login session. It is lost on process death, which forces a new login. */
public final class Session {
    private User user;
    private Set<String> permissions = Collections.emptySet();
    private List<String> roles = Collections.emptyList();

    public synchronized void start(User user, List<String> roles, List<String> permissions) {
        this.user = user;
        this.roles = roles;
        this.permissions = new HashSet<>(permissions);
    }

    public synchronized void end() {
        user = null;
        roles = Collections.emptyList();
        permissions = Collections.emptySet();
    }

    public synchronized boolean isLoggedIn() {
        return user != null;
    }

    public synchronized User user() {
        return user;
    }

    public synchronized Long userId() {
        return user == null ? null : user.id;
    }

    public synchronized boolean has(String permission) {
        return permissions.contains(permission);
    }

    public synchronized String rolesLabel() {
        return roles.isEmpty() ? "No role" : String.join(", ", roles);
    }
}
