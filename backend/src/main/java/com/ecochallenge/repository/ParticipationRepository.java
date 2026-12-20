package com.ecochallenge.repository;
import com.ecochallenge.model.Participation;
import com.ecochallenge.model.ParticipationMedia;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.*;
import org.springframework.stereotype.Repository;
import java.sql.*; import java.util.*;

@Repository
public class ParticipationRepository {
    private final JdbcTemplate jdbc;
    public ParticipationRepository(JdbcTemplate jdbc){ this.jdbc=jdbc; }
    private final RowMapper<Participation> mapper = (rs,rn) -> {
        Participation p=new Participation();
        p.setId(rs.getLong("id")); p.setChallengeId(rs.getLong("challenge_id")); p.setUserId(rs.getLong("user_id"));
        p.setDescription(rs.getString("description")); p.setStatus(rs.getString("status")); p.setPointsAwarded(rs.getInt("points_awarded"));
        Timestamp s=rs.getTimestamp("submitted_at"); if(s!=null) p.setSubmittedAt(s.toLocalDateTime());
        Timestamp r=rs.getTimestamp("reviewed_at"); if(r!=null) p.setReviewedAt(r.toLocalDateTime());
        long rb=rs.getLong("reviewed_by"); if(!rs.wasNull()) p.setReviewedBy(rb);
        return p; };
    private final RowMapper<ParticipationMedia> mediaMapper = (rs,rn) -> {
        ParticipationMedia m=new ParticipationMedia();
        m.setId(rs.getLong("id")); m.setParticipationId(rs.getLong("participation_id")); m.setFileName(rs.getString("file_name"));
        m.setFilePath(rs.getString("file_path")); m.setFileType(rs.getString("file_type")); m.setFileSize(rs.getLong("file_size"));
        return m; };

    public Optional<Participation> findById(Long id){ return jdbc.query("SELECT * FROM participations WHERE id=?", mapper, id).stream().findFirst(); }
    public Optional<Participation> findByChallengeAndUser(Long challengeId, Long userId){
        return jdbc.query("SELECT * FROM participations WHERE challenge_id=? AND user_id=?", mapper, challengeId, userId).stream().findFirst(); }
    public List<Participation> findByUser(Long userId){ return jdbc.query("SELECT * FROM participations WHERE user_id=? ORDER BY submitted_at DESC", mapper, userId); }
    public List<Participation> findByStatus(String status){ return jdbc.query("SELECT * FROM participations WHERE status=? ORDER BY submitted_at ASC", mapper, status); }
    public List<Participation> findAll(){ return jdbc.query("SELECT * FROM participations ORDER BY submitted_at DESC", mapper); }

    public Long create(Long challengeId, Long userId, String description){
        KeyHolder kh=new GeneratedKeyHolder();
        jdbc.update(con->{ PreparedStatement ps=con.prepareStatement(
            "INSERT INTO participations(challenge_id,user_id,description,status) VALUES(?,?,?,'PENDING')", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,challengeId); ps.setLong(2,userId); ps.setString(3,description); return ps; }, kh);
        return kh.getKey().longValue();
    }
    public void addMedia(Long participationId, String fileName, String filePath, String fileType, long fileSize){
        jdbc.update("INSERT INTO participation_media(participation_id,file_name,file_path,file_type,file_size) VALUES(?,?,?,?,?)",
            participationId, fileName, filePath, fileType, fileSize);
    }
    public List<ParticipationMedia> findMedia(Long participationId){
        return jdbc.query("SELECT * FROM participation_media WHERE participation_id=? ORDER BY id", mediaMapper, participationId);
    }
    public int markApprovedIfPending(Long id, Long reviewerId, int points){
        return jdbc.update("UPDATE participations SET status='APPROVED', points_awarded=?, reviewed_at=NOW(), reviewed_by=? WHERE id=? AND status='PENDING'",
                points, reviewerId, id);
    }
    public int markRejectedIfPending(Long id, Long reviewerId){
        return jdbc.update("UPDATE participations SET status='REJECTED', points_awarded=0, reviewed_at=NOW(), reviewed_by=? WHERE id=? AND status='PENDING'",
                reviewerId, id);
    }
}
