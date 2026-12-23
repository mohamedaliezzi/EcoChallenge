package com.ecochallenge.controller;

import com.ecochallenge.dto.request.BroadcastRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.ContactMessageRepository;
import com.ecochallenge.repository.NotificationRepository;
import com.ecochallenge.repository.TeamInvitationRepository;
import com.ecochallenge.service.AuditService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Communication côté administration : annonces ciblées, messages du site public et invitations d'équipe. */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOutreachController {
    private final NotificationRepository notifications;
    private final ContactMessageRepository contactMessages;
    private final TeamInvitationRepository invitations;
    private final AuditService audit;
    private final UserService userService;

    public AdminOutreachController(NotificationRepository notifications, ContactMessageRepository contactMessages,
                                   TeamInvitationRepository invitations, AuditService audit, UserService userService) {
        this.notifications = notifications;
        this.contactMessages = contactMessages;
        this.invitations = invitations;
        this.audit = audit;
        this.userService = userService;
    }

    @PostMapping("/notifications/broadcast")
    public Map<String, Object> broadcast(@Valid @RequestBody BroadcastRequest req) {
        boolean targeted = List.of("TEAM", "USER").contains(req.getAudience());
        if (targeted && req.getTargetId() == null) throw new BadRequestException("targetId is required for this audience");
        int sent = notifications.broadcast(req.getAudience(), req.getTargetId(), req.getTitle().trim(), req.getMessage().trim());
        audit.record("SEND_NOTIFICATION", "NOTIFICATION", targeted ? req.getTargetId() : null,
                req.getAudience() + " (" + sent + ") : " + req.getTitle().trim());
        return Map.of("recipients", sent);
    }

    @GetMapping("/contact-messages")
    public Object messages(@RequestParam(name = "handled", required = false) Boolean handled,
                           @RequestParam(name = "page", required = false) Integer page,
                           @RequestParam(name = "size", required = false) Integer size) {
        List<Map<String, Object>> rows = contactMessages.list().stream()
                .filter(m -> handled == null || handled.equals(m.get("handled"))).toList();
        Map<String, String> sort = Map.of("created_at", "created_at");
        return PaginationUtil.paginateMaps(rows, PaginationUtil.parse(page, size, null, sort, "created_at", "desc"), sort);
    }

    @PatchMapping("/contact-messages/{id}")
    public Map<String, Object> handle(@PathVariable long id, @RequestParam boolean handled) {
        if (contactMessages.setHandled(id, handled, userService.getCurrentEntity().getId()) == 0) throw new NotFoundException("Message not found");
        audit.record(handled ? "HANDLE_CONTACT" : "REOPEN_CONTACT", "CONTACT_MESSAGE", id, null);
        return Map.of("id", id, "handled", handled);
    }

    @GetMapping("/teams/{id}/invitations")
    public List<Map<String, Object>> teamInvitations(@PathVariable long id) { return invitations.forTeam(id); }
}
