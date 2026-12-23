package com.ecochallenge.service;
import com.ecochallenge.dto.request.ChallengeRequest;
import com.ecochallenge.exception.*;
import com.ecochallenge.model.Challenge;
import com.ecochallenge.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class ChallengeService {
    private final ChallengeRepository challengeRepository;
    private final CategoryRepository categoryRepository;
    private final com.ecochallenge.repository.AuditLogRepository auditLogRepository;
    public ChallengeService(ChallengeRepository challengeRepository, CategoryRepository categoryRepository,
                            com.ecochallenge.repository.AuditLogRepository auditLogRepository){
        this.challengeRepository=challengeRepository; this.categoryRepository=categoryRepository;
        this.auditLogRepository=auditLogRepository; }

    public List<Challenge> list(String status, Long categoryId, String difficulty, String q){
        return challengeRepository.findAll(status, categoryId, difficulty, q);
    }
    public Challenge get(Long id){ return challengeRepository.findById(id).orElseThrow(() -> new NotFoundException("Challenge not found")); }
    /** Défi du jour : rotation quotidienne, identique pour tous, parmi les défis actifs et ouverts aujourd'hui. */
    public Challenge daily(){
        java.time.LocalDate today = java.time.LocalDate.now();
        List<Challenge> open = challengeRepository.findAll("ACTIVE", null, null, null).stream()
                .filter(c -> !today.isBefore(c.getStartDate()) && !today.isAfter(c.getEndDate()))
                .sorted(java.util.Comparator.comparing(Challenge::getId)).toList();
        if(open.isEmpty()) throw new NotFoundException("No challenge available today");
        return open.get((int) (today.toEpochDay() % open.size()));
    }
    @Transactional
    public Challenge create(ChallengeRequest req, Long creatorId){
        categoryRepository.findById(req.getCategoryId()).orElseThrow(() -> new BadRequestException("Category not found"));
        validate(req);
        Challenge c = fromReq(req, creatorId);
        Long id = challengeRepository.create(c);
        auditLogRepository.log(creatorId, "CREATE_CHALLENGE", "CHALLENGE", id, req.getTitle());
        return get(id);
    }
    @Transactional
    public Challenge update(Long id, ChallengeRequest req, Long actorId){
        get(id);
        categoryRepository.findById(req.getCategoryId()).orElseThrow(() -> new BadRequestException("Category not found"));
        validate(req);
        Challenge c = fromReq(req, null);
        challengeRepository.update(id, c);
        auditLogRepository.log(actorId, "UPDATE_CHALLENGE", "CHALLENGE", id, req.getTitle());
        return get(id);
    }
    @Transactional
    public void delete(Long id, Long actorId){
        Challenge c = get(id);
        if (challengeRepository.countParticipations(id) > 0) {
            challengeRepository.archive(id);
            auditLogRepository.log(actorId, "ARCHIVE_CHALLENGE", "CHALLENGE", id, c.getTitle());
            return;
        }
        challengeRepository.delete(id);
        auditLogRepository.log(actorId, "DELETE_CHALLENGE", "CHALLENGE", id, c.getTitle());
    }
    private void validate(ChallengeRequest req){
        if(req.getEndDate().isBefore(req.getStartDate())) throw new BadRequestException("endDate must be >= startDate");
        if(!List.of("EASY","MEDIUM","HARD").contains(req.getDifficulty())) throw new BadRequestException("Invalid difficulty");
        if(!List.of("DRAFT","ACTIVE","INACTIVE","ARCHIVED").contains(req.getStatus())) throw new BadRequestException("Invalid status");
    }
    private Challenge fromReq(ChallengeRequest req, Long creatorId){
        Challenge c = new Challenge();
        c.setCategoryId(req.getCategoryId()); c.setCreatedBy(creatorId); c.setTitle(req.getTitle().trim());
        c.setDescription(req.getDescription()); c.setInstructions(req.getInstructions()); c.setImageUrl(req.getImageUrl());
        c.setPoints(req.getPoints()); c.setDifficulty(req.getDifficulty()); c.setStartDate(req.getStartDate()); c.setEndDate(req.getEndDate()); c.setStatus(req.getStatus());
        return c;
    }
}
