package com.ecochallenge.service;
import com.ecochallenge.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.*; import java.nio.file.*; import java.util.*;

@Service
public class FileStorageService {
    private final Path root;
    private static final Set<String> ALLOWED = Set.of("image/jpeg","image/png","image/webp","image/gif","application/pdf");
    private static final long MAX = 5L * 1024 * 1024;
    public FileStorageService(@Value("${app.upload-dir}") String uploadDir) throws IOException {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }
    public StoredFile store(MultipartFile file) throws IOException {
        if(file == null || file.isEmpty()) throw new BadRequestException("File is empty");
        if(file.getSize() > MAX) throw new BadRequestException("File too large (max 5MB)");
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        if(!ALLOWED.contains(ct)) throw new BadRequestException("File type not allowed: " + ct);
        String original = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if(dot >= 0) ext = original.substring(dot).toLowerCase().replaceAll("[^a-z0-9.]", "");
        String safe = UUID.randomUUID().toString().replace("-","") + ext;
        Path target = root.resolve(safe);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return new StoredFile(original, safe, ct, file.getSize());
    }
    public record StoredFile(String originalName, String storedName, String contentType, long size) {}
}
