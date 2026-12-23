package com.ecochallenge.repository;
import com.ecochallenge.model.User;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.*; import java.util.*;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;
    public UserRepository(JdbcTemplate jdbc){ this.jdbc = jdbc; }

    private final RowMapper<User> mapper = (rs, rn) -> {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setBio(rs.getString("bio"));
        u.setAvatarUrl(rs.getString("avatar_url"));
        u.setCity(rs.getString("city"));
        u.setTotalPoints(rs.getInt("total_points"));
        u.setEnabled(rs.getBoolean("enabled"));
        Timestamp c = rs.getTimestamp("created_at"); if(c!=null) u.setCreatedAt(c.toLocalDateTime());
        Timestamp up = rs.getTimestamp("updated_at"); if(up!=null) u.setUpdatedAt(up.toLocalDateTime());
        return u;
    };

    public Optional<User> findByEmail(String email){
        List<User> list = jdbc.query("SELECT * FROM users WHERE email = ?", mapper, email);
        return list.stream().findFirst();
    }
    public Optional<User> findById(Long id){
        List<User> list = jdbc.query("SELECT * FROM users WHERE id = ?", mapper, id);
        return list.stream().findFirst();
    }
    public List<User> findAll(){ return jdbc.query("SELECT * FROM users ORDER BY id DESC", mapper); }

    /** Liste administrative avec recherche et filtres, sans exposer le hash. */
    public List<Map<String,Object>> findAllForAdmin(String q, Boolean enabled, String role){
        StringBuilder sql = new StringBuilder("SELECT u.id,u.full_name,u.email,u.bio,u.avatar_url,u.city,u.total_points,u.enabled,u.created_at " +
                "FROM users u WHERE 1=1");
        List<Object> args = new java.util.ArrayList<>();
        if(q != null && !q.isBlank()){ sql.append(" AND (LOWER(u.full_name) LIKE ? OR LOWER(u.email) LIKE ?)"); String like="%"+q.toLowerCase()+"%"; args.add(like); args.add(like); }
        if(enabled != null){ sql.append(" AND u.enabled=?"); args.add(enabled); }
        if(role != null && !role.isBlank()){ sql.append(" AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name=?)"); args.add(role); }
        sql.append(" ORDER BY u.id DESC LIMIT 500");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    /** Recherche de participants à inviter : aucune donnée de contact exposée. */
    public List<Map<String,Object>> searchPublic(String q, Long excludedUserId, int limit){
        String escaped = q.toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return jdbc.queryForList("SELECT u.id, u.full_name, u.city, " +
                "EXISTS(SELECT 1 FROM team_members tm WHERE tm.user_id=u.id) AS in_team " +
                "FROM users u WHERE u.enabled=TRUE AND u.id<>? AND LOWER(u.full_name) LIKE ? ESCAPE '!' " +
                "ORDER BY u.full_name, u.id LIMIT ?", excludedUserId, "%" + escaped + "%", limit);
    }

    public int setEnabled(Long id, boolean enabled){ return jdbc.update("UPDATE users SET enabled=? WHERE id=?", enabled, id); }

    public int updatePassword(Long id, String hash){ return jdbc.update("UPDATE users SET password_hash=? WHERE id=?", hash, id); }

    public int removeRole(Long userId, String roleName){
        return jdbc.update("DELETE ur FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=? AND r.name=?", userId, roleName);
    }

    public void replaceRole(Long userId, String roleName){
        jdbc.update("DELETE ur FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=? AND r.name IN ('PARTICIPANT','MODERATOR','ADMIN')", userId);
        addRole(userId, roleName);
    }

    public Long create(User u){
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO users(full_name,email,password_hash,bio,city,enabled) VALUES(?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, u.getFullName());
            ps.setString(2, u.getEmail());
            ps.setString(3, u.getPasswordHash());
            ps.setString(4, u.getBio());
            ps.setString(5, u.getCity());
            ps.setBoolean(6, u.isEnabled());
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public void updateProfile(Long id, String fullName, String bio, String city, String avatarUrl){
        jdbc.update("UPDATE users SET full_name=?, bio=?, city=?, avatar_url=? WHERE id=?",
                fullName, bio, city, avatarUrl, id);
    }

    public void addPoints(Long userId, int delta){
        jdbc.update("UPDATE users SET total_points = total_points + ? WHERE id = ?", delta, userId);
    }

    public List<String> findRoleNames(Long userId){
        return jdbc.queryForList("SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id=r.id WHERE ur.user_id=? ORDER BY r.name", String.class, userId);
    }

    public void addRole(Long userId, String roleName){
        jdbc.update("INSERT IGNORE INTO user_roles(user_id, role_id) SELECT ?, id FROM roles WHERE name=?", userId, roleName);
    }
}
