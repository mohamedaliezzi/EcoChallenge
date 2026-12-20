package com.ecochallenge.service;
import com.ecochallenge.dto.request.ChallengeRequest;
import com.ecochallenge.exception.*;
import com.ecochallenge.model.Challenge;
import com.ecochallenge.repository.*;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class ChallengeService {
    private final ChallengeRepository challengeRepository;
    private final CategoryRepository categoryRepository;
    public ChallengeService(ChallengeRepository challengeRepository, CategoryRepository categoryRepository){
        this.challengeRepository=challengeRepository; this.categoryRepository=categoryRepository; }

    public List<Challenge> list(String status, Long categoryId, String difficulty, String q){
        return challengeRepository.findAll(status, categoryId, difficulty, q);
    }
    public Challenge get(Long id){ return challengeRepository.findById(id).orElseThrow(() -> new NotFoundException("Challenge not found")); }
    public Challenge create(ChallengeRequest req, Long creatorId){
        categoryRepository.findById(req.getCategoryId()).orElseThrow(() -> new BadRequestException("Category not found"));
        validate(req);
        Challenge c = fromReq(req, creatorId);
        Long id = challengeRepository.create(c);
        return get(id);
    }
    public Challenge update(Long id, ChallengeRequest req){
        get(id);
        categoryRepository.findById(req.getCategoryId()).orElseThrow(() -> new BadRequestException("Category not found"));
        validate(req);
        Challenge c = fromReq(req, null);
        challengeRepository.update(id, c);
        return get(id);
    }
    public void delete(Long id){ get(id); challengeRepository.delete(id); }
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
