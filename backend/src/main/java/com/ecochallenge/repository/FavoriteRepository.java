package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class FavoriteRepository {
    private final JdbcTemplate jdbc;
    public FavoriteRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> list(Long userId) {
        return jdbc.queryForList("SELECT c.* FROM favorites f JOIN challenges c ON c.id=f.challenge_id WHERE f.user_id=? ORDER BY f.created_at DESC", userId);
    }

    public boolean add(Long userId, Long challengeId) {
        return jdbc.update("INSERT IGNORE INTO favorites(user_id,challenge_id) VALUES(?,?)", userId, challengeId) > 0;
    }

    public boolean remove(Long userId, Long challengeId) {
        return jdbc.update("DELETE FROM favorites WHERE user_id=? AND challenge_id=?", userId, challengeId) > 0;
    }
}
