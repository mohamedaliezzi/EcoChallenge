package com.ecochallenge.controller;
import com.ecochallenge.dto.request.ChallengeRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.model.Challenge;
import com.ecochallenge.service.*;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
public class ChallengeController {
    private final ChallengeService challengeService;
    private final UserService userService;
    public ChallengeController(ChallengeService challengeService, UserService userService){ this.challengeService=challengeService; this.userService=userService; }

    private static final Map<String, String> CHALLENGE_COLUMNS = Map.of(
            "id", "id", "title", "title", "points", "points", "startDate", "startDate", "endDate", "endDate");

    private static final Map<String, java.util.Comparator<Challenge>> CHALLENGE_SORT = Map.of(
            "id", java.util.Comparator.comparing(Challenge::getId),
            "title", java.util.Comparator.comparing(Challenge::getTitle, java.util.Comparator.nullsLast(String::compareTo)),
            "points", java.util.Comparator.comparing(Challenge::getPoints),
            "startDate", java.util.Comparator.comparing(Challenge::getStartDate, java.util.Comparator.nullsLast(java.time.LocalDate::compareTo)),
            "endDate", java.util.Comparator.comparing(Challenge::getEndDate, java.util.Comparator.nullsLast(java.time.LocalDate::compareTo)));

    @GetMapping({"/api/challenges", "/api/v1/challenges"})
    public Object list(@RequestParam(name="status", required=false) String status,
                       @RequestParam(name="categoryId", required=false) Long categoryId,
                       @RequestParam(name="difficulty", required=false) String difficulty,
                       @RequestParam(name="q", required=false) String q,
                       @RequestParam(name="page", required=false) Integer page,
                       @RequestParam(name="size", required=false) Integer size,
                       @RequestParam(name="sort", required=false) String sort,
                       jakarta.servlet.http.HttpServletRequest request){
        List<Challenge> list = challengeService.list(status, categoryId, difficulty, q);
        if (!isAdmin()) list = list.stream().filter(c -> !"DRAFT".equals(c.getStatus())).toList();
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, CHALLENGE_COLUMNS, "id", "asc");
            return PaginationUtil.paginate(list, spec, CHALLENGE_SORT);
        }
        return list;
    }

    @GetMapping({"/api/challenges/daily", "/api/v1/challenges/daily"})
    public Challenge daily(){ return challengeService.daily(); }

    @GetMapping({"/api/challenges/{id}", "/api/v1/challenges/{id}"})
    public Challenge get(@PathVariable("id") Long id){
        Challenge c = challengeService.get(id);
        if ("DRAFT".equals(c.getStatus()) && !isAdmin()) throw new com.ecochallenge.exception.NotFoundException("Challenge not found");
        return c;
    }

    /** Un brouillon n'est visible que de l'administration. */
    private boolean isAdmin(){
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    @PostMapping({"/api/admin/challenges", "/api/v1/admin/challenges"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Challenge> create(@Valid @RequestBody ChallengeRequest req){
        Long userId = userService.getCurrentEntity().getId();
        return ResponseEntity.ok(challengeService.create(req, userId));
    }

    @PutMapping({"/api/admin/challenges/{id}", "/api/v1/admin/challenges/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Challenge> update(@PathVariable("id") Long id, @Valid @RequestBody ChallengeRequest req){
        return ResponseEntity.ok(challengeService.update(id, req, userService.getCurrentEntity().getId()));
    }

    @DeleteMapping({"/api/admin/challenges/{id}", "/api/v1/admin/challenges/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiMessage> delete(@PathVariable("id") Long id){
        challengeService.delete(id, userService.getCurrentEntity().getId());
        return ResponseEntity.ok(new ApiMessage("Deleted or archived"));
    }
}
