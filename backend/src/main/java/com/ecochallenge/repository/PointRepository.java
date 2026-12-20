package com.ecochallenge.repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public class PointRepository {
    private final JdbcTemplate jdbc;
    public PointRepository(JdbcTemplate jdbc){ this.jdbc=jdbc; }

    /** Idempotent: returns true if inserted, false if duplicate reference. */
    public boolean award(Long userId, Long participationId, int amount, String reference, String description){
        int n = jdbc.update("INSERT IGNORE INTO point_transactions(user_id,participation_id,amount,type,reference,description) VALUES(?,?,?, 'EARN', ?, ?)",
                userId, participationId, amount, reference, description);
        return n > 0;
    }

    public List<Map<String,Object>> findByUser(Long userId){
        return jdbc.queryForList("SELECT * FROM point_transactions WHERE user_id=? ORDER BY created_at DESC", userId);
    }

    public List<Map<String,Object>> leaderboard(String period){
        String dateFilter = "";
        if("week".equals(period)) dateFilter = "AND pt.created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)";
        else if("month".equals(period)) dateFilter = "AND pt.created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)";
        String sql = "SELECT u.id as user_id, u.full_name, u.city, COALESCE(SUM(pt.amount),0) as points " +
                "FROM users u LEFT JOIN point_transactions pt ON pt.user_id=u.id AND pt.type='EARN' " + dateFilter +
                " GROUP BY u.id, u.full_name, u.city ORDER BY points DESC, u.full_name ASC LIMIT 100";
        return jdbc.queryForList(sql);
    }
}
