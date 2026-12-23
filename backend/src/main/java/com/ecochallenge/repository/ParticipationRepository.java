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
        return jdbc.query("SELECT * FROM participations WHERE challenge_id=? AND user_id=? ORDER BY id DESC LIMIT 1", mapper, challengeId, userId).stream().findFirst(); }
    public List<Participation> findByUser(Long userId){ return jdbc.query("SELECT * FROM participations WHERE user_id=? ORDER BY submitted_at DESC", mapper, userId); }
    public List<Participation> findByStatus(String status){ return jdbc.query("SELECT * FROM participations WHERE status=? ORDER BY submitted_at ASC", mapper, status); }
    public List<Participation> findAll(){ return jdbc.query("SELECT * FROM participations ORDER BY submitted_at DESC", mapper); }

    private static String searchWhere(String status, String q, Long userId, List<Object> args){
        StringBuilder w = new StringBuilder(" FROM participations p JOIN users u ON u.id=p.user_id JOIN challenges c ON c.id=p.challenge_id WHERE 1=1");
        if(status != null){ w.append(" AND p.status=?"); args.add(status); }
        if(userId != null){ w.append(" AND p.user_id=?"); args.add(userId); }
        if(q != null && !q.isBlank()){
            w.append(" AND (LOWER(u.full_name) LIKE ? OR LOWER(c.title) LIKE ?)");
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%"; args.add(like); args.add(like);
        }
        return w.toString();
    }
    public int countSearch(String status, String q, Long userId){
        List<Object> args = new ArrayList<>();
        Integer n = jdbc.queryForObject("SELECT COUNT(*)" + searchWhere(status, q, userId, args), Integer.class, args.toArray());
        return n == null ? 0 : n;
    }
    /** Les demandes en attente sont servies de la plus ancienne à la plus récente ; les autres dans l'ordre inverse. */
    public List<Participation> search(String status, String q, Long userId, int page, int size){
        List<Object> args = new ArrayList<>();
        String where = searchWhere(status, q, userId, args);
        String dir = "PENDING".equals(status) ? "ASC" : "DESC";
        args.add(size); args.add(page * size);
        return jdbc.query("SELECT p.*" + where + " ORDER BY p.submitted_at " + dir + ", p.id " + dir + " LIMIT ? OFFSET ?", mapper, args.toArray());
    }

    public Long create(Long challengeId, Long userId, String description){
        KeyHolder kh=new GeneratedKeyHolder();
        jdbc.update(con->{ PreparedStatement ps=con.prepareStatement(
            "INSERT INTO participations(challenge_id,user_id,description,status) VALUES(?,?,?,'PENDING')", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,challengeId); ps.setLong(2,userId); ps.setString(3,description); return ps; }, kh);
        return kh.getKey().longValue();
    }

    public int deleteByIdAndUser(Long participationId, Long userId){
        return jdbc.update("DELETE FROM participations WHERE id=? AND user_id=? AND status='REJECTED'", participationId, userId);
    }
    public void addMedia(Long participationId, String fileName, String filePath, String fileType, long fileSize){
        jdbc.update("INSERT INTO participation_media(participation_id,file_name,file_path,file_type,file_size) VALUES(?,?,?,?,?)",
            participationId, fileName, filePath, fileType, fileSize);
    }
    public List<ParticipationMedia> findMedia(Long participationId){
        return jdbc.query("SELECT * FROM participation_media WHERE participation_id=? ORDER BY id", mediaMapper, participationId);
    }

    public Optional<ParticipationMedia> findMediaByIdAndParticipation(Long mediaId, Long participationId){
        return jdbc.query("SELECT * FROM participation_media WHERE id=? AND participation_id=?", mediaMapper, mediaId, participationId)
                .stream().findFirst();
    }

    public Optional<ParticipationMedia> findMediaById(Long mediaId){
        return jdbc.query("SELECT * FROM participation_media WHERE id=?", mediaMapper, mediaId).stream().findFirst();
    }
    public int markApprovedIfPending(Long id, Long reviewerId, int points){
        return jdbc.update("UPDATE participations SET status='APPROVED', points_awarded=?, reviewed_at=NOW(), reviewed_by=? WHERE id=? AND status='PENDING'",
                points, reviewerId, id);
    }

    public int setPointsAwarded(Long id, int points){
        return jdbc.update("UPDATE participations SET points_awarded=? WHERE id=?", points, id);
    }

    public int markRejectedIfPending(Long id, Long reviewerId){
        return jdbc.update("UPDATE participations SET status='REJECTED', points_awarded=0, reviewed_at=NOW(), reviewed_by=? WHERE id=? AND status='PENDING'",
                reviewerId, id);
    }

    /** Dernier commentaire de modération, ou null si la participation n'a pas été commentée. */
    public String latestReviewComment(Long participationId){
        List<String> rows = jdbc.queryForList(
                "SELECT comment FROM participation_reviews WHERE participation_id=? ORDER BY id DESC LIMIT 1", String.class, participationId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void addReview(Long participationId, Long reviewerId, String decision, String comment){
        jdbc.update("INSERT INTO participation_reviews(participation_id,reviewer_id,decision,comment) VALUES(?,?,?,?)",
                participationId, reviewerId, decision, comment);
    }
}
