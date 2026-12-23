package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Persistance des empreintes de refresh/reset tokens, révocations et versions de jetons. */
@Repository
public class TokenRepository {
    private final JdbcTemplate jdbc;

    public TokenRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public int currentTokenVersion(Long userId) {
        List<Integer> rows = jdbc.queryForList(
                "SELECT token_version FROM user_token_versions WHERE user_id=?", Integer.class, userId);
        return rows.isEmpty() ? 1 : rows.get(0);
    }

    public void bumpTokenVersion(Long userId) {
        jdbc.update("INSERT INTO user_token_versions(user_id, token_version) VALUES(?, 2) " +
                "ON DUPLICATE KEY UPDATE token_version = token_version + 1", userId);
    }

    public boolean isAccessRevoked(String jti) {
        if (jti == null || jti.isBlank()) return true;
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM revoked_access_tokens WHERE jti=? AND expires_at > NOW()", Integer.class, jti);
        return n != null && n > 0;
    }

    /** Toutes les expirations sont écrites avec l'horloge MySQL (FROM_UNIXTIME/NOW) pour éviter tout décalage de fuseau. */
    public void revokeAccess(String jti, Long userId, long expiresAtEpochSeconds) {
        jdbc.update("INSERT IGNORE INTO revoked_access_tokens(jti, user_id, expires_at) VALUES(?,?,FROM_UNIXTIME(?))",
                jti, userId, expiresAtEpochSeconds);
        jdbc.update("DELETE FROM revoked_access_tokens WHERE expires_at < NOW()");
    }

    public void createRefreshToken(Long userId, String tokenHash, String familyId, long expiresAtEpochSeconds) {
        jdbc.update("INSERT INTO refresh_tokens(user_id, token_hash, family_id, expires_at) VALUES(?,?,?,FROM_UNIXTIME(?))",
                userId, tokenHash, familyId, expiresAtEpochSeconds);
    }

    public Map<String, Object> findRefreshByHash(String tokenHash) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, user_id, token_hash, family_id, expires_at, used_at, revoked_at, replaced_by_hash " +
                "FROM refresh_tokens WHERE token_hash=?", tokenHash);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Rotation atomique : échoue si le refresh a déjà été utilisé, révoqué ou expiré. */
    public boolean rotateRefresh(String oldHash, String newHash) {
        return jdbc.update("UPDATE refresh_tokens SET used_at=NOW(), revoked_at=NOW(), replaced_by_hash=? " +
                        "WHERE token_hash=? AND used_at IS NULL AND revoked_at IS NULL AND expires_at > NOW()",
                newHash, oldHash) == 1;
    }

    public boolean isRefreshExpired(String tokenHash) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE token_hash=? AND expires_at <= NOW()", Integer.class, tokenHash);
        return n != null && n > 0;
    }

    public void revokeFamily(String familyId) {
        jdbc.update("UPDATE refresh_tokens SET revoked_at=NOW() WHERE family_id=? AND revoked_at IS NULL", familyId);
    }

    public void revokeAllRefreshForUser(Long userId) {
        jdbc.update("UPDATE refresh_tokens SET revoked_at=NOW() WHERE user_id=? AND revoked_at IS NULL", userId);
    }

    public void createPasswordResetToken(Long userId, String tokenHash, long expiresAtEpochSeconds) {
        jdbc.update("UPDATE password_reset_tokens SET used_at=NOW() WHERE user_id=? AND used_at IS NULL", userId);
        jdbc.update("INSERT INTO password_reset_tokens(user_id, token_hash, expires_at) VALUES(?,?,FROM_UNIXTIME(?))",
                userId, tokenHash, expiresAtEpochSeconds);
    }

    public Map<String, Object> findValidResetByHash(String tokenHash) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, user_id, token_hash, expires_at, used_at FROM password_reset_tokens " +
                "WHERE token_hash=? AND used_at IS NULL AND expires_at > NOW()", tokenHash);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public boolean consumeResetToken(String tokenHash) {
        return jdbc.update("UPDATE password_reset_tokens SET used_at=NOW() " +
                "WHERE token_hash=? AND used_at IS NULL AND expires_at > NOW()", tokenHash) == 1;
    }

    public void revokeAllResetForUser(Long userId) {
        jdbc.update("UPDATE password_reset_tokens SET used_at=NOW() WHERE user_id=? AND used_at IS NULL", userId);
    }
}
