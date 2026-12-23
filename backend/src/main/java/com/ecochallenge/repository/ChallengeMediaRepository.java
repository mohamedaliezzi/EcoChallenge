package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

/** Galerie et ressources des défis (P2). */
@Repository
public class ChallengeMediaRepository {
    private final JdbcTemplate jdbc;
    public ChallengeMediaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> list(long challengeId) {
        return jdbc.queryForList(
                "SELECT id, challenge_id, file_name, file_type, file_size, caption, created_by, created_at " +
                "FROM challenge_media WHERE challenge_id=? ORDER BY id", challengeId);
    }

    public Map<String, Object> find(long challengeId, long mediaId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, file_name, file_path, file_type FROM challenge_media WHERE id=? AND challenge_id=?", mediaId, challengeId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long create(long challengeId, String fileName, String filePath, String fileType,
                       long fileSize, String caption, Long createdBy) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO challenge_media(challenge_id,file_name,file_path,file_type,file_size,caption,created_by) " +
                    "VALUES(?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, challengeId);
            ps.setString(2, fileName);
            ps.setString(3, filePath);
            ps.setString(4, fileType);
            ps.setLong(5, fileSize);
            ps.setString(6, caption);
            ps.setObject(7, createdBy);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }
}
