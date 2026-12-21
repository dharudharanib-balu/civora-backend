package com.civora.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    public static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024L * 1024L;

    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".gif"
    );

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String storeComplaintImage(MultipartFile file) {
        if (file == null) {
            return null;
        }

        String originalFilename = file.getOriginalFilename();
        if (file.isEmpty()) {
            if (!StringUtils.hasText(originalFilename)) {
                return null;
            }
            throw new ComplaintException(HttpStatus.BAD_REQUEST, "Uploaded image file is empty.");
        }

        if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Image file size must not exceed 5 MB."
            );
        }

        String contentType = file.getContentType() != null
                ? file.getContentType().toLowerCase(Locale.ROOT).trim()
                : "";
        if (!ALLOWED_CONTENT_TYPES.containsKey(contentType)) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Only image files (JPG, JPEG, PNG, WEBP, GIF) are allowed."
            );
        }

        String extension = resolveSafeExtension(originalFilename, contentType);
        String storedFilename = UUID.randomUUID() + extension;

        try {
            Files.createDirectories(uploadRoot);
            Path targetPath = uploadRoot.resolve(storedFilename).normalize();
            if (!targetPath.startsWith(uploadRoot)) {
                throw new ComplaintException(HttpStatus.BAD_REQUEST, "Invalid upload file path.");
            }
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/" + storedFilename;
        } catch (IOException ex) {
            throw new ComplaintException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to store uploaded image file."
            );
        }
    }

    private String resolveSafeExtension(String originalFilename, String contentType) {
        if (StringUtils.hasText(originalFilename)) {
            String cleaned = StringUtils.cleanPath(originalFilename);
            int dotIndex = cleaned.lastIndexOf('.');
            if (dotIndex >= 0) {
                String ext = cleaned.substring(dotIndex).toLowerCase(Locale.ROOT);
                if (!ALLOWED_EXTENSIONS.contains(ext)) {
                    throw new ComplaintException(
                            HttpStatus.BAD_REQUEST,
                            "Unsupported image file extension. Allowed extensions: jpg, jpeg, png, webp, gif."
                    );
                }
                return ext;
            }
        }
        return ALLOWED_CONTENT_TYPES.get(contentType);
    }
}
