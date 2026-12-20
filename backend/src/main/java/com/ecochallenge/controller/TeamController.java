package com.ecochallenge.controller;
import com.ecochallenge.dto.request.TeamRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.exception.*;
import com.ecochallenge.service.UserService;
import com.ecochallenge.repository.AuditLogRepository;
import jakarta.validation.Valid;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.*;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.sql.*; import java.util.*;

@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private final JdbcTemplate jdbc;
    private final UserService userService;
    private final AuditLogRepository audit;
    public TeamController(JdbcTemplate jdbc, UserService userService, AuditLogRepository audit){ this.jdbc=jdbc; this.userService=userService; this.audit=audit; }

    @GetMapping
    public List<Map<String,Object>> list(){
        String sql = "SELECT t.id, t.name, t.description, t.owner_id, u.full_name as owner_name, " +
                "(SELECT COUNT(*) FROM team_members tm WHERE tm.team_id=t.id) as members_count, " +
                "(SELECT COALESCE(SUM(u2.total_points),0) FROM team_members tm2 JOIN users u2 ON u2.id=tm2.user_id WHERE tm2.team_id=t.id) as points " +
                "FROM teams t JOIN users u ON u.id=t.owner_id ORDER BY points DESC, t.name";
        return jdbc.queryForList(sql);
    }

    @GetMapping("/{id}")
    public Map<String,Object> get(@PathVariable Long id){
        List<Map<String,Object>> rows = jdbc.queryForList("SELECT t.id,t.name,t.description,t.owner_id,u.full_name as owner_name FROM teams t JOIN users u ON u.id=t.owner_id WHERE t.id=?", id);
        if(rows.isEmpty()) throw new NotFoundException("Team not found");
        Map<String,Object> t = new LinkedHashMap<>(rows.get(0));
        t.put("members", jdbc.queryForList("SELECT u.id, u.full_name, u.city, u.total_points, tm.role FROM team_members tm JOIN users u ON u.id=tm.user_id WHERE tm.team_id=? ORDER BY tm.role DESC, u.full_name", id));
        return t;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String,Object>> create(@Valid @RequestBody TeamRequest req){
        Long userId = userService.getCurrentEntity().getId();
        // one team per owner name uniqueness handled by DB; also limit: user can own? allow multiple but name unique
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO teams(name,description,owner_id) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, req.getName().trim()); ps.setString(2, req.getDescription()); ps.setLong(3, userId); return ps;
        }, kh);
        Long id = kh.getKey().longValue();
        jdbc.update("INSERT IGNORE INTO team_members(team_id,user_id,role) VALUES(?,?,'OWNER')", id, userId);
        audit.log(userId, "CREATE_TEAM", "TEAM", id, req.getName());
        return ResponseEntity.ok(get(id));
    }

    @PostMapping("/{id}/join")
    @Transactional
    public ResponseEntity<ApiMessage> join(@PathVariable Long id){
        get(id);
        Long userId = userService.getCurrentEntity().getId();
        // enforce single-team membership for simplicity
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM team_members WHERE user_id=?", Integer.class, userId);
        if(count != null && count > 0) throw new BadRequestException("You already belong to a team. Leave it first.");
        jdbc.update("INSERT IGNORE INTO team_members(team_id,user_id,role) VALUES(?,?,'MEMBER')", id, userId);
        audit.log(userId, "JOIN_TEAM", "TEAM", id, null);
        return ResponseEntity.ok(new ApiMessage("Joined team"));
    }

    @PostMapping("/{id}/leave")
    @Transactional
    public ResponseEntity<ApiMessage> leave(@PathVariable Long id){
        get(id);
        Long userId = userService.getCurrentEntity().getId();
        List<Map<String,Object>> rows = jdbc.queryForList("SELECT role FROM team_members WHERE team_id=? AND user_id=?", id, userId);
        if(rows.isEmpty()) throw new BadRequestException("You are not a member of this team");
        String role = String.valueOf(rows.get(0).get("role"));
        if("OWNER".equals(role)){
            Integer members = jdbc.queryForObject("SELECT COUNT(*) FROM team_members WHERE team_id=?", Integer.class, id);
            if(members != null && members > 1) throw new BadRequestException("Owner cannot leave a team that still has members");
            jdbc.update("DELETE FROM team_members WHERE team_id=? AND user_id=?", id, userId);
            jdbc.update("DELETE FROM teams WHERE id=?", id);
            audit.log(userId, "DELETE_TEAM", "TEAM", id, "owner left");
            return ResponseEntity.ok(new ApiMessage("Team deleted"));
        }
        jdbc.update("DELETE FROM team_members WHERE team_id=? AND user_id=?", id, userId);
        audit.log(userId, "LEAVE_TEAM", "TEAM", id, null);
        return ResponseEntity.ok(new ApiMessage("Left team"));
    }
}
