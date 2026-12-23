package com.ecochallenge.controller;

import com.ecochallenge.service.LeaderboardService;
import com.ecochallenge.util.PaginationUtil;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class LeaderboardController {
    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) { this.leaderboardService = leaderboardService; }

    /** Contrat v1 : pagination complète (content/page/size/totalElements/totalPages/sort). */
    @GetMapping("/api/v1/leaderboard")
    public Map<String, Object> usersPageV1(@RequestParam(name = "period", required = false, defaultValue = "all") String period,
                                           @RequestParam(name = "page", required = false) Integer page,
                                           @RequestParam(name = "size", required = false) Integer size,
                                           @RequestParam(name = "sort", required = false) String sort) {
        return leaderboardService.usersPage(period, page, size, sort);
    }

    @GetMapping("/api/v1/leaderboard/teams")
    public Map<String, Object> teamsPageV1(@RequestParam(name = "period", required = false, defaultValue = "all") String period,
                                           @RequestParam(name = "page", required = false) Integer page,
                                           @RequestParam(name = "size", required = false) Integer size,
                                           @RequestParam(name = "sort", required = false) String sort) {
        return leaderboardService.teamsPage(period, page, size, sort);
    }

    /** Routes historiques conservées : liste, pagination opt-in via page/size. */
    @GetMapping({"/api/leaderboard", "/api/leaderboard/"})
    public Object leaderboard(@RequestParam(name = "period", required = false, defaultValue = "all") String period,
                              @RequestParam(name = "page", required = false) Integer page,
                              @RequestParam(name = "size", required = false) Integer size,
                              @RequestParam(name = "sort", required = false) String sort) {
        if (PaginationUtil.requested(page, size)) return leaderboardService.usersPage(period, page, size, sort);
        List<Map<String, Object>> users = leaderboardService.users(period);
        return users;
    }

    @GetMapping("/api/leaderboard/teams")
    public Object teams(@RequestParam(name = "period", required = false, defaultValue = "all") String period,
                        @RequestParam(name = "page", required = false) Integer page,
                        @RequestParam(name = "size", required = false) Integer size,
                        @RequestParam(name = "sort", required = false) String sort) {
        if (PaginationUtil.requested(page, size)) return leaderboardService.teamsPage(period, page, size, sort);
        return leaderboardService.teams(period);
    }
}