package com.ecochallenge.controller;
import com.ecochallenge.repository.PointRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {
    private final PointRepository pointRepository;
    private final JdbcTemplate jdbc;
    public LeaderboardController(PointRepository pointRepository, JdbcTemplate jdbc){ this.pointRepository=pointRepository; this.jdbc=jdbc; }

    @GetMapping
    public List<Map<String,Object>> leaderboard(@RequestParam(name="period", required=false, defaultValue="all") String period){
        return pointRepository.leaderboard(period);
    }

    @GetMapping("/teams")
    public List<Map<String,Object>> teams(){
        String sql = "SELECT t.id as team_id, t.name, COALESCE(SUM(u.total_points),0) as points, COUNT(tm.user_id) as members " +
                "FROM teams t LEFT JOIN team_members tm ON tm.team_id=t.id LEFT JOIN users u ON u.id=tm.user_id " +
                "GROUP BY t.id, t.name ORDER BY points DESC, t.name ASC";
        return jdbc.queryForList(sql);
    }
}
