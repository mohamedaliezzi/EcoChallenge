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

    public int sumEarnedForParticipation(Long participationId){
        Integer n = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE participation_id=? AND type='EARN'",
                Integer.class, participationId);
        return n == null ? 0 : n;
    }

    public boolean adjust(Long userId, int amount, String reference, String description){
        int n = jdbc.update("INSERT IGNORE INTO point_transactions(user_id,amount,type,reference,description) VALUES(?,?, 'ADJUST', ?, ?)",
                userId, amount, reference, description);
        return n > 0;
    }

    public boolean recordSpend(Long userId, Long rewardId, int cost, String reference, String description){
        int n = jdbc.update("INSERT IGNORE INTO point_transactions(user_id,reward_id,amount,type,reference,description) VALUES(?,?,?,'SPEND',?,?)",
                userId, rewardId, -cost, reference, description);
        return n > 0;
    }

    public int balance(Long userId){
        Integer n = jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE user_id=?", Integer.class, userId);
        return n == null ? 0 : n;
    }

    /** Reference de transaction concurrente : verrouille la ligne utilisateur puis cumule. */
    public int balanceForUpdate(Long userId){
        jdbc.queryForObject("SELECT total_points FROM users WHERE id=? FOR UPDATE", Integer.class, userId);
        Integer n = jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE user_id=?", Integer.class, userId);
        return n == null ? 0 : n;
    }

    public List<Map<String,Object>> findByUser(Long userId){
        return jdbc.queryForList("SELECT * FROM point_transactions WHERE user_id=? ORDER BY created_at DESC", userId);
    }

    public String leaderboardQuery(String period){
        String dateFilter = "";
        if("week".equals(period)) dateFilter = "AND pt.created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)";
        else if("month".equals(period)) dateFilter = "AND pt.created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)";
        return "SELECT u.id as user_id, u.full_name, u.city, COALESCE(SUM(pt.amount),0) as points " +
                "FROM users u LEFT JOIN point_transactions pt ON pt.user_id=u.id AND pt.type='EARN' " + dateFilter +
                " GROUP BY u.id, u.full_name, u.city";
    }

    public List<Map<String,Object>> leaderboard(String period){
        return jdbc.queryForList(leaderboardQuery(period) + " ORDER BY points DESC, u.full_name ASC LIMIT 100");
    }
}
