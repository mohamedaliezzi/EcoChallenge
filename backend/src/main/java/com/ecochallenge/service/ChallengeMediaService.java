package com.ecochallenge.service;

import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.ChallengeMediaRepository;
import com.ecochallenge.repository.ChallengeRepository;
import com.ecochallenge.util.PaginationUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Galerie et ressources des défis (§8.1 P2) : mêmes contrôles de fichiers que les preuves. */
@Service
public class ChallengeMediaService {
    private static final Map<String, String> MEDIA_SORT = Map.of(
            "id", "id", "fileName", "file_name", "fileSize", "file_size");

    private static final java.util.Set<String> SERVED_TYPES = java.util.Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf");

    private final ChallengeMediaRepository repo;
    private final ChallengeRepository challenges;
    private final FileStorageService storage;

    public ChallengeMediaService(ChallengeMediaRepository repo, ChallengeRepository challenges,
                                 FileStorageService storage) {
        this.repo = repo;
        this.challenges = challenges;
        this.storage = storage;
    }

    public Object list(long challengeId, Integer page, Integer size, String sort) {
        if (challenges.findById(challengeId).isEmpty()) throw new NotFoundException("Challenge not found");
        List<Map<String, Object>> rows = repo.list(challengeId);
        rows.forEach(row -> row.put("url", mediaUrl(challengeId, ((Number) row.get("id")).longValue())));
        PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, MEDIA_SORT, "id", "asc");
        return PaginationUtil.paginateMaps(rows, spec, MEDIA_SORT);
    }

    @Transactional
    public Map<String, Object> add(long challengeId, MultipartFile file, String caption, Long adminId) throws IOException {
        if (challenges.findById(challengeId).isEmpty()) throw new NotFoundException("Challenge not found");
        FileStorageService.StoredFile stored = storage.store(file);
        long id;
        try {
            id = repo.create(challengeId, stored.originalName(), stored.storedName(),
                    stored.contentType(), stored.size(), caption, adminId);
        } catch (RuntimeException e) {
            storage.deleteQuietly(stored.storedName());
            throw e;
        }
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("id", id);
        out.put("challenge_id", challengeId);
        out.put("file_name", stored.originalName());
        out.put("file_type", stored.contentType());
        out.put("file_size", stored.size());
        out.put("caption", caption);
        out.put("url", mediaUrl(challengeId, id));
        return out;
    }

    /** Le type renvoyé est relu dans le fichier stocké, jamais repris du nom fourni à l'envoi. */
    public ParticipationService.MediaDownload download(long challengeId, long mediaId) throws IOException {
        Map<String, Object> media = repo.find(challengeId, mediaId);
        if (media == null) throw new NotFoundException("Media not found for this challenge");
        String path = String.valueOf(media.get("file_path"));
        String type = storage.detectStoredContentType(path);
        if (!SERVED_TYPES.contains(type)) type = "application/octet-stream";
        return new ParticipationService.MediaDownload(storage.loadAsResource(path), String.valueOf(media.get("file_name")), type);
    }

    private static String mediaUrl(long challengeId, long mediaId) {
        return "/api/challenges/" + challengeId + "/media/" + mediaId;
    }
}
