package com.ecochallenge.controller;
import com.ecochallenge.service.UserService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/rewards")
public class RewardController {
    private final JdbcTemplate jdbc;
    private final UserService userService;
    public RewardController(JdbcTemplate jdbc, UserService userService){ this.jdbc=jdbc; this.userService=userService; }

    @GetMapping
    public List<Map<String,Object>> list(){ return jdbc.queryForList("SELECT * FROM rewards WHERE active=TRUE ORDER BY points_cost ASC"); }

    @GetMapping("/me")
    public List<Map<String,Object>> mine(){
        Long userId = userService.getCurrentEntity().getId();
        return jdbc.queryForList("SELECT ur.*, r.name as reward_name, r.description as reward_description FROM user_rewards ur JOIN rewards r ON r.id=ur.reward_id WHERE ur.user_id=? ORDER BY ur.created_at DESC", userId);
    }
}
