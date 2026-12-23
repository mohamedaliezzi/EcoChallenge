package com.ecochallenge.service;

import com.ecochallenge.dto.request.ForgotPasswordRequest;
import com.ecochallenge.dto.request.ResetPasswordRequest;
import com.ecochallenge.dto.response.AuthResponse;
import com.ecochallenge.exception.ApiException;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.AuditLogRepository;
import com.ecochallenge.repository.TokenRepository;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/** Gestion complète des jetons : émission, rotation des refresh, révocation et reset password. */
@Service
public class TokenService {
    private final JwtUtil jwtUtil;
    private final TokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetDelivery passwordResetDelivery;
    private final UserService userService;
    private final long refreshExpirationMs;
    private final long resetExpirationMinutes;

    public TokenService(JwtUtil jwtUtil, TokenRepository tokenRepository, UserRepository userRepository,
                        AuditLogRepository auditLogRepository, PasswordEncoder passwordEncoder,
                        PasswordResetDelivery passwordResetDelivery, UserService userService,
                        @Value("${app.security.refresh-token-expiration-ms:604800000}") long refreshExpirationMs,
                        @Value("${app.security.password-reset-expiration-minutes:15}") long resetExpirationMinutes) {
        this.jwtUtil = jwtUtil;
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordResetDelivery = passwordResetDelivery;
        this.userService = userService;
        this.refreshExpirationMs = refreshExpirationMs;
        this.resetExpirationMinutes = resetExpirationMinutes;
    }

    /** Émet un access JWT signé et un refresh token opaque (stocké uniquement en empreinte SHA-256). */
    @Transactional
    public AuthResponse issueTokens(User user) {
        int version = tokenRepository.currentTokenVersion(user.getId());
        String access = jwtUtil.generateToken(user.getEmail(), version);
        String refresh = jwtUtil.generateOpaqueToken();
        String family = UUID.randomUUID().toString();
        tokenRepository.createRefreshToken(user.getId(), JwtUtil.sha256Hex(refresh), family,
                java.time.Instant.now().plusMillis(refreshExpirationMs).getEpochSecond());
        return new AuthResponse(access, refresh, jwtUtil.getExpirationMs() / 1000, userService.toResponse(user));
    }

    /** Rotation avec détection de réutilisation : révoque toute la famille en cas de rejeu.
     * La révocation doit survivre au 401 renvoyé : les ApiException n'annulent donc pas la transaction. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        String hash = JwtUtil.sha256Hex(rawRefreshToken);
        Map<String, Object> row = tokenRepository.findRefreshByHash(hash);
        if (row == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        String family = String.valueOf(row.get("family_id"));
        Long userId = ((Number) row.get("user_id")).longValue();
        if (row.get("used_at") != null || row.get("revoked_at") != null) {
            tokenRepository.revokeFamily(family);
            auditLogRepository.log(userId, "REFRESH_REUSE_DETECTED", "TOKEN", null, "family=" + family);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token reuse detected");
        }
        String newRefresh = jwtUtil.generateOpaqueToken();
        String newHash = JwtUtil.sha256Hex(newRefresh);
        if (!tokenRepository.rotateRefresh(hash, newHash)) {
            tokenRepository.revokeFamily(family);
            String message = tokenRepository.isRefreshExpired(hash) ? "Refresh token expired" : "Refresh token reuse detected";
            if (!"Refresh token expired".equals(message)) {
                auditLogRepository.log(userId, "REFRESH_REUSE_DETECTED", "TOKEN", null, "family=" + family);
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, message);
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        if (!user.isEnabled()) throw new ApiException(HttpStatus.UNAUTHORIZED, "Account disabled");
        int version = tokenRepository.currentTokenVersion(userId);
        String access = jwtUtil.generateToken(user.getEmail(), version);
        tokenRepository.createRefreshToken(userId, newHash, family,
                java.time.Instant.now().plusMillis(refreshExpirationMs).getEpochSecond());
        auditLogRepository.log(userId, "REFRESH_TOKEN_ROTATED", "TOKEN", null, "family=" + family);
        return new AuthResponse(access, newRefresh, jwtUtil.getExpirationMs() / 1000, userService.toResponse(user));
    }

    /** Déconnexion : révocation du jti courant + de tous les refresh et invalidation des access du user. */
    @Transactional
    public void logout(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7);
            if (jwtUtil.isValid(token)) {
                String email = jwtUtil.extractEmail(token);
                userRepository.findByEmail(email).ifPresent(user -> {
                    tokenRepository.revokeAccess(jwtUtil.extractJti(token), user.getId(),
                            jwtUtil.extractExpiration(token).toInstant().getEpochSecond());
                    invalidateUserTokens(user.getId(), "LOGOUT");
                });
            }
        }
    }

    /** Invalide tous les jetons existants d'un utilisateur (changement de mot de passe, désactivation, rôle, logout). */
    @Transactional
    public void invalidateUserTokens(Long userId, String reason) {
        tokenRepository.bumpTokenVersion(userId);
        tokenRepository.revokeAllRefreshForUser(userId);
        tokenRepository.revokeAllResetForUser(userId);
        auditLogRepository.log(userId, "TOKENS_INVALIDATED", "TOKEN", null, reason);
    }

    /** Demande de reset : réponse uniforme pour ne pas révéler l'existence d'un compte. */
    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest req) {
        userRepository.findByEmail(req.getEmail().trim().toLowerCase()).ifPresent(user -> {
            if (!user.isEnabled()) return;
            String raw = jwtUtil.generateOpaqueToken();
            tokenRepository.createPasswordResetToken(user.getId(), JwtUtil.sha256Hex(raw),
                    java.time.Instant.now().plusSeconds(resetExpirationMinutes * 60).getEpochSecond());
            passwordResetDelivery.sendResetLink(user.getEmail(), raw);
            auditLogRepository.log(user.getId(), "PASSWORD_RESET_REQUESTED", "USER", user.getId(), null);
        });
    }

    public void validateResetToken(String rawToken) {
        if (rawToken == null || tokenRepository.findValidResetByHash(JwtUtil.sha256Hex(rawToken)) == null) {
            throw new BadRequestException("Invalid or expired reset token");
        }
    }

    /** Usage unique : consomme le token, met à jour le mot de passe et révoque tous les jetons actifs. */
    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        if (req.getToken() == null || req.getToken().isBlank()) {
            throw new BadRequestException("Invalid or expired reset token");
        }
        String hash = JwtUtil.sha256Hex(req.getToken());
        Map<String, Object> row = tokenRepository.findValidResetByHash(hash);
        if (row == null) throw new BadRequestException("Invalid or expired reset token");
        Long userId = ((Number) row.get("user_id")).longValue();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Invalid or expired reset token"));
        if (!tokenRepository.consumeResetToken(hash)) {
            throw new BadRequestException("Invalid or expired reset token");
        }
        userRepository.updatePassword(userId, passwordEncoder.encode(req.getNewPassword()));
        invalidateUserTokens(userId, "PASSWORD_RESET");
        auditLogRepository.log(userId, "PASSWORD_RESET_COMPLETED", "USER", userId, null);
    }
}
