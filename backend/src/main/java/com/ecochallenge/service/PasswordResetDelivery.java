package com.ecochallenge.service;

/** Interface d'envoi configurable : aucune implémentation SMTP/fournisseur n'est codée en dur. */
public interface PasswordResetDelivery {
    void sendResetLink(String email, String rawToken);
}
