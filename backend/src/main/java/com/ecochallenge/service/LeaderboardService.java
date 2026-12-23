package com.ecochallenge.service;

import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.repository.PointRepository;
import com.ecochallenge.repository.TeamRepository;
import com.ecochallenge.util.PaginationUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class LeaderboardService {
    private final PointRepository pointRepository;
    private final TeamRepository teamRepository;
    private final JdbcTemplate jdbc;

    private static final Map<String, String> USER_SORT = Map.of(
            "points", "points", "user_id", "user_id", "full_name", "full_name", "city", "city");
    private static final Map<String, String> TEAM_SORT = Map.of(
            "points", "points", "name", "name", "members", "members", "team_id", "team_id");

    public LeaderboardService(PointRepository pointRepository, TeamRepository teamRepository, JdbcTemplate jdbc) {
        this.pointRepository = pointRepository;
        this.teamRepository = teamRepository;
        this.jdbc = jdbc;
    }

    private String normalize(String period) {
        String p = period == null ? "all" : period.toLowerCase(java.util.Locale.ROOT);
        if (!List.of("all", "week", "month").contains(p)) throw new BadRequestException("period must be all, week or month");
        return p;
    }

    public List<Map<String, Object>> users(String period) {
        return pointRepository.leaderboard(normalize(period));
    }

    public Map<String, Object> usersPage(String period, Integer page, Integer size, String sort) {
        String p = normalize(period);
        PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, USER_SORT, "points", "desc");
        return PaginationUtil.queryPage(jdbc,
                "SELECT * FROM (" + pointRepository.leaderboardQuery(p) + ") lb",
                "SELECT COUNT(*) FROM users", new Object[0], spec, "full_name ASC");
    }

    public List<Map<String, Object>> teams(String period) {
        return teamRepository.teamLeaderboard(normalize(period));
    }

    public Map<String, Object> teamsPage(String period, Integer page, Integer size, String sort) {
        String p = normalize(period);
        PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, TEAM_SORT, "points", "desc");
        return PaginationUtil.queryPage(jdbc,
                "SELECT * FROM (" + teamRepository.teamLeaderboardQuery(p) + ") lb",
                "SELECT COUNT(*) FROM teams", new Object[0], spec, "name ASC");
    }
}
