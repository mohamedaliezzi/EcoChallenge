package com.ecochallenge.service;

import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.ForbiddenException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.AuditLogRepository;
import com.ecochallenge.repository.TeamInvitationRepository;
import com.ecochallenge.repository.TeamRepository;
import com.ecochallenge.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** Invitations d'équipe et statuts (§8.1 P1, §9.1). */
@Service
public class TeamInvitationService {
    private final TeamInvitationRepository invitations;
    private final TeamRepository teams;
    private final UserRepository users;
    private final AuditLogRepository audit;

    public TeamInvitationService(TeamInvitationRepository invitations, TeamRepository teams,
                                 UserRepository users, AuditLogRepository audit) {
        this.invitations = invitations;
        this.teams = teams;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public Map<String, Object> invite(long teamId, long inviterId, long inviteeId) {
        Map<String, Object> team = teams.findById(teamId);
        if (team == null) throw new NotFoundException("Team not found");
        if (!Long.valueOf(((Number) team.get("owner_id")).longValue()).equals(inviterId)) {
            throw new ForbiddenException("Only the team owner can send invitations");
        }
        if (inviteeId == inviterId) throw new BadRequestException("You cannot invite yourself");
        if (users.findById(inviteeId).isEmpty()) throw new NotFoundException("Invitee not found");
        if (teams.membershipCount(inviteeId) > 0) {
            throw new BadRequestException("This user already belongs to a team");
        }
        long id;
        try {
            id = invitations.create(teamId, inviterId, inviteeId);
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("An invitation already exists for this user and team");
        }
        audit.log(inviterId, "INVITE_TEAM", "TEAM", teamId, "invitation=" + id);
        return invitations.findById(id);
    }

    public List<Map<String, Object>> mine(long userId) {
        return invitations.mine(userId);
    }

    @Transactional
    public Map<String, Object> respond(long invitationId, long userId, boolean accept) {
        Map<String, Object> invitation = invitations.findById(invitationId);
        if (invitation == null) throw new NotFoundException("Invitation not found");
        if (!Long.valueOf(((Number) invitation.get("invitee_id")).longValue()).equals(userId)) {
            throw new ForbiddenException("This invitation belongs to another user");
        }
        if (!"PENDING".equals(String.valueOf(invitation.get("status")))) {
            throw new BadRequestException("Invitation has already been answered");
        }
        long teamId = ((Number) invitation.get("team_id")).longValue();
        if (accept) {
            if (teams.membershipCount(userId) > 0) {
                throw new BadRequestException("You already belong to a team. Leave it first.");
            }
            if (!invitations.respond(invitationId, userId, "ACCEPTED")) {
                throw new BadRequestException("Invitation has already been answered");
            }
            try {
                teams.addMember(teamId, userId, "MEMBER");
            } catch (DuplicateKeyException e) {
                throw new BadRequestException("You already belong to a team. Leave it first.");
            }
            audit.log(userId, "ACCEPT_TEAM_INVITATION", "TEAM", teamId, "invitation=" + invitationId);
        } else {
            if (!invitations.respond(invitationId, userId, "DECLINED")) {
                throw new BadRequestException("Invitation has already been answered");
            }
            audit.log(userId, "DECLINE_TEAM_INVITATION", "TEAM", teamId, "invitation=" + invitationId);
        }
        return invitations.findById(invitationId);
    }
}
