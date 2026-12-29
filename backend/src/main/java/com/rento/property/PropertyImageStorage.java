package com.rento.property;

import com.rento.api.error.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PropertyImageStorage {

    private static final byte[] PNG_SIGNATURE = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final Path rootDir;
    private final long maxFileBytes;

    public PropertyImageStorage(
            @Value("${rento.uploads.dir:./uploads}") String uploadDir,
            @Value("${rento.uploads.max-file-bytes:5242880}") long maxFileBytes) {
        this.rootDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.maxFileBytes = maxFileBytes;
    }

    public StoredImage store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Uploaded file is empty");
        }
        if (file.getSize() > maxFileBytes) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "FILE_TOO_LARGE",
                    "Image must be at most " + (maxFileBytes / (1024 * 1024)) + " MB");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "Failed to read uploaded file");
        }

        String detectedContentType = detectImageType(content);
        if (detectedContentType == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IMAGE_TYPE",
                    "Only valid JPEG or PNG images are allowed");
        }

        String extension = "image/png".equals(detectedContentType) ? ".png" : ".jpg";
        String generatedName = UUID.randomUUID() + extension;
        Path target = rootDir.resolve(generatedName).normalize();
        if (!target.startsWith(rootDir)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PATH", "Invalid storage path");
        }

        try {
            Files.createDirectories(rootDir);
            Files.write(target, content);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "Failed to store uploaded file");
        }

        return new StoredImage(generatedName, detectedContentType);
    }

    public byte[] load(String storedFileName) {
        Path target = rootDir.resolve(storedFileName).normalize();
        if (!target.startsWith(rootDir) || !Files.exists(target)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_READ_FAILED", "Failed to read image");
        }
    }

    static String detectImageType(byte[] data) {
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= PNG_SIGNATURE.length) {
            boolean matches = true;
            for (int i = 0; i < PNG_SIGNATURE.length; i++) {
                if (data[i] != PNG_SIGNATURE[i]) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return "image/png";
            }
        }
        return null;
    }

    public record StoredImage(String storedFileName, String contentType) {
    }
}
