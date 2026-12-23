package com.ecochallenge.service;

import com.ecochallenge.dto.request.SeasonRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.SeasonRepository;
import com.ecochallenge.util.PaginationUtil;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** Saisons P2 (§9.1, §8.1) : classement calculé sur les transactions réelles, sans données fictives. */
@Service
public class SeasonService {
    private static final Map<String, String> SEASON_SORT = Map.of(
            "id", "id", "startDate", "start_date", "endDate", "end_date");
    private static final Map<String, String> RANKING_SORT = Map.of(
            "rank", "rank_position", "points", "points", "xp", "xp", "userId", "user_id");

    private final SeasonRepository repo;
    private final JdbcTemplate jdbc;

    public SeasonService(SeasonRepository repo, JdbcTemplate jdbc) {
        this.repo = repo;
        this.jdbc = jdbc;
    }

    public Object list(Integer page, Integer size, String sort) {
        PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, SEASON_SORT, "startDate", "desc");
        return PaginationUtil.paginateMaps(repo.findAll(), spec, SEASON_SORT);
    }

    public Map<String, Object> get(long id) {
        Map<String, Object> season = repo.findById(id);
        if (season == null) throw new NotFoundException("Season not found");
        return season;
    }

    public Object ranking(long id, Integer page, Integer size, String sort) {
        get(id);
        repo.refreshRanking(id);
        PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, RANKING_SORT, "rank", "asc");
        return PaginationUtil.queryPage(jdbc,
                "SELECT sr.rank_position as `rank`, sr.user_id, u.full_name, u.city, sr.points, sr.xp, sr.calculated_at " +
                        "FROM season_rankings sr JOIN users u ON u.id=sr.user_id WHERE sr.season_id=?",
                "SELECT COUNT(*) FROM season_rankings WHERE season_id=?",
                new Object[]{id}, spec, "sr.user_id");
    }

    @Transactional
    public Map<String, Object> create(SeasonRequest req) {
        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw new BadRequestException("endDate must be on or after startDate");
        }
        long id;
        try {
            id = repo.create(req);
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("A season with this code already exists");
        }
        return get(id);
    }
}
