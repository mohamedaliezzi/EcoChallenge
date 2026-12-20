package com.ecochallenge.service;
import com.ecochallenge.exception.*;
import com.ecochallenge.model.*;
import com.ecochallenge.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.*;

@Service
public class ParticipationService {
    private final ParticipationRepository participationRepository;
    private final ChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final PointRepository pointRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final FileStorageService fileStorageService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    public ParticipationService(ParticipationRepository participationRepository, ChallengeRepository challengeRepository, UserRepository userRepository, PointRepository pointRepository, NotificationRepository notificationRepository, AuditLogRepository auditLogRepository, FileStorageService fileStorageService, org.springframework.jdbc.core.JdbcTemplate jdbc){
        this.participationRepository=participationRepository; this.challengeRepository=challengeRepository; this.userRepository=userRepository; this.pointRepository=pointRepository; this.notificationRepository=notificationRepository; this.auditLogRepository=auditLogRepository; this.fileStorageService=fileStorageService; this.jdbc=jdbc;
    }

    @Transactional
    public Map<String,Object> submit(Long challengeId, Long userId, String description, List<MultipartFile> files) throws IOException {
        Challenge c = challengeRepository.findById(challengeId).orElseThrow(() -> new NotFoundException("Challenge not found"));
        if(!"ACTIVE".equals(c.getStatus())) throw new BadRequestException("Challenge is not active");
        if(participationRepository.findByChallengeAndUser(challengeId, userId).isPresent()) throw new BadRequestException("You already participated in this challenge");
        Long id = participationRepository.create(challengeId, userId, description);
        if(files != null){
            for(MultipartFile f : files){
                if(f == null || f.isEmpty()) continue;
                FileStorageService.StoredFile stored = fileStorageService.store(f);
                participationRepository.addMedia(id, stored.originalName(), stored.storedName(), stored.contentType(), stored.size());
            }
        }
        auditLogRepository.log(userId, "SUBMIT_PARTICIPATION", "PARTICIPATION", id, "challenge="+challengeId);
        return getDetail(id, userId, false);
    }

    public List<Map<String,Object>> myParticipations(Long userId){
        List<Participation> list = participationRepository.findByUser(userId);
        List<Map<String,Object>> out = new ArrayList<>();
        for(Participation p : list) out.add(enrich(p));
        return out;
    }

    public List<Map<String,Object>> pending(){ return participationRepository.findByStatus("PENDING").stream().map(this::enrich).toList(); }
    public List<Map<String,Object>> all(){ return participationRepository.findAll().stream().map(this::enrich).toList(); }

    public Map<String,Object> getDetail(Long id, Long requesterId, boolean admin){
        Participation p = participationRepository.findById(id).orElseThrow(() -> new NotFoundException("Participation not found"));
        if(!admin && !p.getUserId().equals(requesterId)) throw new ForbiddenException("Not your participation");
        return enrich(p);
    }

    private Map<String,Object> enrich(Participation p){
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("id", p.getId()); m.put("challengeId", p.getChallengeId()); m.put("userId", p.getUserId());
        m.put("description", p.getDescription()); m.put("status", p.getStatus()); m.put("pointsAwarded", p.getPointsAwarded());
        m.put("submittedAt", p.getSubmittedAt()); m.put("reviewedAt", p.getReviewedAt()); m.put("reviewedBy", p.getReviewedBy());
        challengeRepository.findById(p.getChallengeId()).ifPresent(c -> { m.put("challengeTitle", c.getTitle()); m.put("challengePoints", c.getPoints()); });
        userRepository.findById(p.getUserId()).ifPresent(u -> { m.put("userFullName", u.getFullName()); m.put("userEmail", u.getEmail()); });
        List<ParticipationMedia> media = participationRepository.findMedia(p.getId());
        List<Map<String,Object>> mediaOut = new ArrayList<>();
        for(ParticipationMedia me : media){
            Map<String,Object> mm = new LinkedHashMap<>();
            mm.put("id", me.getId()); mm.put("fileName", me.getFileName()); mm.put("fileType", me.getFileType()); mm.put("fileSize", me.getFileSize());
            mm.put("url", "/uploads/" + me.getFilePath());
            mediaOut.add(mm);
        }
        m.put("media", mediaOut);
        return m;
    }

    @Transactional
    public Map<String,Object> approve(Long participationId, Long moderatorId, String comment){
        Participation p = participationRepository.findById(participationId).orElseThrow(() -> new NotFoundException("Participation not found"));
        if(!"PENDING".equals(p.getStatus())) throw new BadRequestException("Participation is not pending");
        Challenge c = challengeRepository.findById(p.getChallengeId()).orElseThrow(() -> new NotFoundException("Challenge not found"));
        int updated = participationRepository.markApprovedIfPending(participationId, moderatorId, c.getPoints());
        if(updated == 0) throw new BadRequestException("Participation is not pending");
        // Idempotent award via unique reference
        String ref = "PARTICIPATION:" + participationId + ":APPROVE";
        boolean inserted = pointRepository.award(p.getUserId(), participationId, c.getPoints(), ref, "Points pour defi " + c.getTitle());
        if(inserted){
            userRepository.addPoints(p.getUserId(), c.getPoints());
        }
        notificationRepository.create(p.getUserId(), "PARTICIPATION_APPROVED", "Participation approuvee",
                "Votre participation au defi \"" + c.getTitle() + "\" a ete approuvee. +" + c.getPoints() + " points.",
                "/participations/" + participationId);
        auditLogRepository.log(moderatorId, "APPROVE_PARTICIPATION", "PARTICIPATION", participationId, comment == null ? "" : comment);
        jdbcInsertReview(participationId, moderatorId, "APPROVED", comment);
        return getDetail(participationId, p.getUserId(), true);
    }

    @Transactional
    public Map<String,Object> reject(Long participationId, Long moderatorId, String comment){
        Participation p = participationRepository.findById(participationId).orElseThrow(() -> new NotFoundException("Participation not found"));
        if(!"PENDING".equals(p.getStatus())) throw new BadRequestException("Participation is not pending");
        Challenge c = challengeRepository.findById(p.getChallengeId()).orElseThrow(() -> new NotFoundException("Challenge not found"));
        int updated = participationRepository.markRejectedIfPending(participationId, moderatorId);
        if(updated == 0) throw new BadRequestException("Participation is not pending");
        String msg = "Votre participation au defi \"" + c.getTitle() + "\" a ete refusee.";
        if(comment != null && !comment.isBlank()) msg += " Motif: " + comment;
        notificationRepository.create(p.getUserId(), "PARTICIPATION_REJECTED", "Participation refusee", msg, "/participations/" + participationId);
        auditLogRepository.log(moderatorId, "REJECT_PARTICIPATION", "PARTICIPATION", participationId, comment == null ? "" : comment);
        jdbcInsertReview(participationId, moderatorId, "REJECTED", comment);
        return getDetail(participationId, p.getUserId(), true);
    }

    private void jdbcInsertReview(Long participationId, Long reviewerId, String decision, String comment){
        jdbc.update("INSERT INTO participation_reviews(participation_id, reviewer_id, decision, comment) VALUES(?,?,?,?)",
                participationId, reviewerId, decision, comment);
    }
}
