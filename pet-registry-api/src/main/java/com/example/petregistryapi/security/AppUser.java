package com.example.petregistryapi.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;

// The logged-in user as Spring Security sees it. We add the database id, so rules can compare it with the URL.
public class AppUser extends User {

    private final int id;

    public AppUser(int id, String username, String passwordHash, boolean blocked,
                   List<GrantedAuthority> authorities) {
        // true/false flags: enabled, account not expired, password not expired, not locked
        super(username, passwordHash, !blocked, true, true, true, authorities);
        this.id = id;
    }

    public int getId() { return id; }
}
