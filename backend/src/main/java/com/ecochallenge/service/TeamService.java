package com.ecochallenge.service;

import com.ecochallenge.dto.request.TeamRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.AuditLogRepository;
import com.ecochallenge.repository.TeamRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TeamService {
    private final TeamRepository repo;
    private final AuditLogRepository audit;

    public TeamService(TeamRepository repo, AuditLogRepository audit) {
        this.repo = repo;
        this.audit = audit;
    }

    public List<Map<String, Object>> list() { return repo.list(); }

    public Map<String, Object> get(Long id) {
        Map<String, Object> team = repo.findById(id);
        if (team == null) throw new NotFoundException("Team not found");
        Map<String, Object> out = new LinkedHashMap<>(team);
        out.put("members", repo.members(id));
        return out;
    }

    /** Équipe courante du participant : "team" et "role" valent null s'il n'en a pas. */
    public Map<String, Object> mine(Long userId) {
        Long teamId = repo.teamIdOf(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("team", teamId == null ? null : get(teamId));
        out.put("role", teamId == null ? null : repo.memberRole(teamId, userId));
        return out;
    }

    @Transactional
    public Map<String, Object> create(TeamRequest req, Long userId) {
        Long id;
        try {
            id = repo.create(req.getName().trim(), req.getDescription(), userId);
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("A team with this name already exists");
        }
        repo.addMember(id, userId, "OWNER");
        audit.log(userId, "CREATE_TEAM", "TEAM", id, req.getName());
        return get(id);
    }

    @Transactional
    public ApiMessage join(Long teamId, Long userId) {
        get(teamId);
        if (repo.membershipCount(userId) > 0) throw new BadRequestException("You already belong to a team. Leave it first.");
        try {
            repo.addMember(teamId, userId, "MEMBER");
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("You already belong to a team. Leave it first.");
        }
        audit.log(userId, "JOIN_TEAM", "TEAM", teamId, null);
        return new ApiMessage("Joined team");
    }

    @Transactional
    public ApiMessage leave(Long teamId, Long userId) {
        get(teamId);
        String role = repo.memberRole(teamId, userId);
        if (role == null) throw new BadRequestException("You are not a member of this team");
        if ("OWNER".equals(role)) {
            if (repo.memberCount(teamId) > 1) throw new BadRequestException("Owner cannot leave a team that still has members");
            repo.removeMember(teamId, userId);
            repo.deleteTeam(teamId);
            audit.log(userId, "DELETE_TEAM", "TEAM", teamId, "owner left");
            return new ApiMessage("Team deleted");
        }
        repo.removeMember(teamId, userId);
        audit.log(userId, "LEAVE_TEAM", "TEAM", teamId, null);
        return new ApiMessage("Left team");
    }
}
