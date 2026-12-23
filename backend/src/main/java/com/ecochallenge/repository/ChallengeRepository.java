package com.ecochallenge.repository;
import com.ecochallenge.model.Challenge;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.*;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.sql.Date;
import java.util.*;

@Repository
public class ChallengeRepository {
    private final JdbcTemplate jdbc;
    public ChallengeRepository(JdbcTemplate jdbc){ this.jdbc=jdbc; }
    private final RowMapper<Challenge> mapper = (rs,rn) -> {
        Challenge c=new Challenge();
        c.setId(rs.getLong("id")); c.setCategoryId(rs.getLong("category_id")); c.setCreatedBy(rs.getLong("created_by"));
        c.setTitle(rs.getString("title")); c.setDescription(rs.getString("description")); c.setInstructions(rs.getString("instructions"));
        c.setImageUrl(rs.getString("image_url")); c.setPoints(rs.getInt("points")); c.setDifficulty(rs.getString("difficulty"));
        Date sd=rs.getDate("start_date"); if(sd!=null) c.setStartDate(sd.toLocalDate());
        Date ed=rs.getDate("end_date"); if(ed!=null) c.setEndDate(ed.toLocalDate());
        c.setStatus(rs.getString("status")); return c; };

    public List<Challenge> findAll(String status, Long categoryId, String difficulty, String q){
        StringBuilder sql = new StringBuilder("SELECT * FROM challenges WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if(status!=null && !status.isBlank()){ sql.append(" AND status=?"); args.add(status); }
        if(categoryId!=null){ sql.append(" AND category_id=?"); args.add(categoryId); }
        if(difficulty!=null && !difficulty.isBlank()){ sql.append(" AND difficulty=?"); args.add(difficulty); }
        if(q!=null && !q.isBlank()){ sql.append(" AND (LOWER(title) LIKE ? OR LOWER(description) LIKE ?)"); String like="%"+q.toLowerCase()+"%"; args.add(like); args.add(like); }
        sql.append(" ORDER BY created_at DESC");
        return jdbc.query(sql.toString(), mapper, args.toArray());
    }
    public Optional<Challenge> findById(Long id){ return jdbc.query("SELECT * FROM challenges WHERE id=?", mapper, id).stream().findFirst(); }
    public Long create(Challenge c){
        KeyHolder kh=new GeneratedKeyHolder();
        jdbc.update(con->{ PreparedStatement ps=con.prepareStatement(
            "INSERT INTO challenges(category_id,created_by,title,description,instructions,image_url,points,difficulty,start_date,end_date,status) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,c.getCategoryId()); ps.setLong(2,c.getCreatedBy()); ps.setString(3,c.getTitle()); ps.setString(4,c.getDescription());
            ps.setString(5,c.getInstructions()); ps.setString(6,c.getImageUrl()); ps.setInt(7,c.getPoints()); ps.setString(8,c.getDifficulty());
            ps.setDate(9, Date.valueOf(c.getStartDate())); ps.setDate(10, Date.valueOf(c.getEndDate())); ps.setString(11,c.getStatus()); return ps; }, kh);
        return kh.getKey().longValue();
    }
    public void update(Long id, Challenge c){
        jdbc.update("UPDATE challenges SET category_id=?,title=?,description=?,instructions=?,image_url=?,points=?,difficulty=?,start_date=?,end_date=?,status=? WHERE id=?",
            c.getCategoryId(), c.getTitle(), c.getDescription(), c.getInstructions(), c.getImageUrl(), c.getPoints(), c.getDifficulty(),
            Date.valueOf(c.getStartDate()), Date.valueOf(c.getEndDate()), c.getStatus(), id);
    }
    public void delete(Long id){ jdbc.update("DELETE FROM challenges WHERE id=?", id); }

    public int countParticipations(Long challengeId){
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE challenge_id=?", Integer.class, challengeId);
        return n == null ? 0 : n;
    }

    public void archive(Long id){ jdbc.update("UPDATE challenges SET status='ARCHIVED' WHERE id=?", id); }
}
