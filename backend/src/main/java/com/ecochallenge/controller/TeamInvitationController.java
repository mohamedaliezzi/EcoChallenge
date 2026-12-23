package com.ecochallenge.controller;

import com.ecochallenge.dto.request.InvitationResponseRequest;
import com.ecochallenge.service.TeamInvitationService;
import com.ecochallenge.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Invitations d'équipe et statuts (§8.1 P1, §9.1). */
@RestController
public class TeamInvitationController {
    private final TeamInvitationService service;
    private final UserService userService;

    public TeamInvitationController(TeamInvitationService service, UserService userService) {
        this.service = service;
        this.userService = userService;
    }

    @PostMapping({"/api/v1/teams/{teamId}/invitations", "/api/teams/{teamId}/invitations"})
    public Map<String, Object> invite(@PathVariable long teamId, @RequestParam long inviteeId) {
        return service.invite(teamId, userService.getCurrentEntity().getId(), inviteeId);
    }

    @GetMapping({"/api/v1/teams/invitations/mine", "/api/teams/invitations/mine"})
    public List<Map<String, Object>> mine() {
        return service.mine(userService.getCurrentEntity().getId());
    }

    @PostMapping({"/api/v1/teams/invitations/{id}/respond", "/api/teams/invitations/{id}/respond"})
    public Map<String, Object> respond(@PathVariable long id, @Valid @RequestBody InvitationResponseRequest req) {
        return service.respond(id, userService.getCurrentEntity().getId(), req.getAccept());
    }
}
