package com.ecochallenge.service;

import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {
    private final Path root;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf");
    private static final long MAX = 5L * 1024 * 1024;

    public FileStorageService(@Value("${app.upload-dir}") String uploadDir) throws IOException {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    public StoredFile store(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new BadRequestException("File is empty");
        if (file.getSize() > MAX) throw new BadRequestException("File too large (max 5MB)");

        String declared = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String detected = detectContentType(file);
        String effectiveType = selectAllowedType(declared, detected);

        String original = sanitizeOriginalName(file.getOriginalFilename());
        String ext = extensionForType(effectiveType);
        String safe = UUID.randomUUID().toString().replace("-", "") + ext;
        Path target = root.resolve(safe).normalize();
        if (!target.startsWith(root)) throw new BadRequestException("Invalid file path");

        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return new StoredFile(original, safe, effectiveType, file.getSize());
    }

    public Resource loadAsResource(String storedName) throws IOException {
        if (storedName == null || storedName.isBlank() || storedName.contains("..") || storedName.contains("/") || storedName.contains("\\")) {
            throw new NotFoundException("File not found");
        }
        Path file = root.resolve(storedName).normalize();
        if (!file.startsWith(root) || !Files.exists(file) || !Files.isRegularFile(file)) {
            throw new NotFoundException("File not found");
        }
        return new UrlResource(file.toUri());
    }

    public void deleteQuietly(String storedName) {
        if (storedName == null || storedName.isBlank()) return;
        try {
            Path file = root.resolve(storedName).normalize();
            if (file.startsWith(root)) Files.deleteIfExists(file);
        } catch (Exception ignored) {
            // best-effort cleanup
        }
    }

    public String detectStoredContentType(String storedName) {
        try {
            Path file = root.resolve(storedName).normalize();
            if (!file.startsWith(root) || !Files.exists(file)) return "application/octet-stream";
            String probed = Files.probeContentType(file);
            if (probed != null && ALLOWED_TYPES.contains(probed.toLowerCase(Locale.ROOT))) return probed.toLowerCase(Locale.ROOT);
            try (InputStream is = Files.newInputStream(file)) {
                String detected = detectByMagic(is.readNBytes(16));
                return detected != null ? detected : "application/octet-stream";
            }
        } catch (Exception e) {
            return "application/octet-stream";
        }
    }

    private String selectAllowedType(String declared, String detected) {
        // Strict: upload content must be recognised by magic bytes. Filename extension is never trusted.
        if (detected == null || !ALLOWED_TYPES.contains(detected)) throw new BadRequestException("File type not allowed");
        if (declared != null && !declared.isBlank() && !declared.equals(detected)
                && !(detected.equals("image/jpeg") && declared.equals("image/jpg"))) {
            throw new BadRequestException("File content type does not match file content");
        }
        return detected;
    }

    private String detectContentType(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream()) {
            return detectByMagic(is.readNBytes(16));
        }
    }

    /** Detects type from content only. Returns null when the bytes are not a recognised allowed type. */
    private String detectByMagic(byte[] header) {
        if (header == null || header.length < 4) return null;
        // JPEG FF D8 FF
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) return "image/jpeg";
        // PNG 89 50 4E 47
        if ((header[0] & 0xFF) == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47) return "image/png";
        // GIF87a / GIF89a
        if (header[0] == 'G' && header[1] == 'I' && header[2] == 'F' && header[3] == '8') return "image/gif";
        // PDF %PDF
        if (header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F') return "application/pdf";
        // WEBP: RIFF....WEBP
        if (header.length >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') return "image/webp";
        return null;
    }

    private String extensionForType(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/gif" -> ".gif";
            case "image/webp" -> ".webp";
            case "application/pdf" -> ".pdf";
            default -> "";
        };
    }

    private String sanitizeOriginalName(String original) {
        if (original == null || original.isBlank()) return "upload";
        String name = original.replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.isBlank()) return "upload";
        return name.length() > 120 ? name.substring(name.length() - 120) : name;
    }

    public record StoredFile(String originalName, String storedName, String contentType, long size) {}
}
