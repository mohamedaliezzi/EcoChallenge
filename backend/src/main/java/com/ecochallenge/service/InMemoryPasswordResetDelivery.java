package com.ecochallenge.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Solution contrôlée pour les tests et le développement local uniquement.
 * Active uniquement si app.security.password-reset.delivery=in-memory ;
 * le token n'est jamais exposé via une route HTTP ni écrit dans les logs.
 */
@Component
@ConditionalOnProperty(name = "app.security.password-reset.delivery", havingValue = "in-memory")
public class InMemoryPasswordResetDelivery implements PasswordResetDelivery {
    private final AtomicReference<String> lastToken = new AtomicReference<>();

    @Override
    public void sendResetLink(String email, String rawToken) {
        lastToken.set(rawToken);
    }

    public Optional<String> lastToken() { return Optional.ofNullable(lastToken.get()); }

    public void clear() { lastToken.set(null); }
}
