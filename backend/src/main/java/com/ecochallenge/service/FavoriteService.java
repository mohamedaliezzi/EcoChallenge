package com.ecochallenge.service;

import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.ChallengeRepository;
import com.ecochallenge.repository.FavoriteRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class FavoriteService {
    private final FavoriteRepository repo;
    private final ChallengeRepository challengeRepository;

    public FavoriteService(FavoriteRepository repo, ChallengeRepository challengeRepository) {
        this.repo = repo;
        this.challengeRepository = challengeRepository;
    }

    public List<Map<String, Object>> list(Long userId) { return repo.list(userId); }

    public ApiMessage add(Long userId, Long challengeId) {
        challengeRepository.findById(challengeId).orElseThrow(() -> new NotFoundException("Challenge not found"));
        repo.add(userId, challengeId);
        return new ApiMessage("Added to favorites");
    }

    public ApiMessage remove(Long userId, Long challengeId) {
        repo.remove(userId, challengeId);
        return new ApiMessage("Removed from favorites");
    }
}
