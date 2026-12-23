package com.ecochallenge.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Implémentation par défaut (sans fournisseur email configuré) : journalise uniquement
 * qu'une demande a été émise, sans jamais exposer le token ni l'adresse complète.
 */
@Component
@ConditionalOnProperty(name = "app.security.password-reset.delivery", havingValue = "logging", matchIfMissing = true)
public class LoggingPasswordResetDelivery implements PasswordResetDelivery {
    private static final Logger log = LoggerFactory.getLogger(LoggingPasswordResetDelivery.class);

    @Override
    public void sendResetLink(String email, String rawToken) {
        log.info("Password reset requested; configure a mail provider to deliver the link (token redacted).");
    }
}
