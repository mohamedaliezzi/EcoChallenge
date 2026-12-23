package com.ecochallenge.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/** UserDetails enrichi de l'identifiant interne, utilisé pour la vérification de version des jetons. */
public class CustomUserDetails extends User {
    private final Long userId;

    public CustomUserDetails(Long userId, String username, String password, boolean enabled,
                             Collection<? extends GrantedAuthority> authorities) {
        super(username, password, enabled, true, true, true, authorities);
        this.userId = userId;
    }

    public Long getUserId() { return userId; }
}
