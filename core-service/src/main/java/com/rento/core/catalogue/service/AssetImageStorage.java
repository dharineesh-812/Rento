package com.rento.core.catalogue.service;

import com.rento.core.api.ApiException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AssetImageStorage {

    private static final byte[] PNG_SIG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final Path rootDir;
    private final long maxFileBytes;

    public AssetImageStorage(
            @Value("${rento.uploads.dir:./uploads}") String uploadDir,
            @Value("${rento.uploads.max-file-bytes:5242880}") long maxFileBytes) {
        this.rootDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.maxFileBytes = maxFileBytes;
    }

    public StoredObject store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Uploaded image is empty");
        }
        if (file.getSize() > maxFileBytes) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", "Image must be at most 5 MiB");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "Failed to read image");
        }
        String mime = detectMimeType(content);
        if (mime == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE_TYPE",
                    "Only valid JPEG, PNG, or WebP images are allowed");
        }
        String ext = switch (mime) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        String objectKey = UUID.randomUUID() + ext;
        Path target = rootDir.resolve(objectKey).normalize();
        if (!target.startsWith(rootDir)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PATH", "Invalid object key");
        }
        try {
            Files.createDirectories(rootDir);
            Files.write(target, content);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "Failed to store image");
        }
        return new StoredObject(objectKey, mime, content.length);
    }

    public byte[] load(String objectKey) {
        Path target = rootDir.resolve(objectKey).normalize();
        if (!target.startsWith(rootDir) || !Files.exists(target)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_READ_FAILED", "Failed to read image");
        }
    }

    public void deleteQuietly(String objectKey) {
        try {
            Path target = rootDir.resolve(objectKey).normalize();
            if (target.startsWith(rootDir)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // Cleanup is best-effort; orphan GC handles leftovers in production.
        }
    }

    static String detectMimeType(byte[] data) {
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= PNG_SIG.length) {
            boolean png = true;
            for (int i = 0; i < PNG_SIG.length; i++) {
                if (data[i] != PNG_SIG[i]) {
                    png = false;
                    break;
                }
            }
            if (png) {
                return "image/png";
            }
        }
        if (data.length >= 12) {
            String riff = new String(data, 0, 4, StandardCharsets.US_ASCII);
            String webp = new String(data, 8, 4, StandardCharsets.US_ASCII);
            if ("RIFF".equals(riff) && "WEBP".equals(webp)) {
                return "image/webp";
            }
        }
        return null;
    }

    public record StoredObject(String objectKey, String mimeType, int bytes) {
    }
}
