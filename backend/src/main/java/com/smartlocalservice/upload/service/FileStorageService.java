package com.smartlocalservice.upload.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.user.domain.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Persists profile photos to {uploads.dir}/{ROLE}/{userId}/photo.{ext} and
 * returns the public relative path /uploads/{ROLE}/{userId}/photo.{ext}
 * (lld.md §3.9). Old file is deleted on overwrite; names are server-generated.
 */
@Service
public class FileStorageService {

    private final Path rootDir;
    private final ImageValidator imageValidator;

    public FileStorageService(@Value("${app.uploads.dir}") String uploadsDir, ImageValidator imageValidator) {
        this.rootDir = Path.of(uploadsDir).toAbsolutePath().normalize();
        this.imageValidator = imageValidator;
        try {
            Files.createDirectories(rootDir);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create uploads directory: " + rootDir, e);
        }
    }

    public String storeProfilePhoto(User user, MultipartFile file) {
        imageValidator.validate(file);
        String ext = imageValidator.storageExtension(file);
        String role = user.getRole().name();

        deleteExistingPhoto(user.getPhotoPath());

        Path targetDir = rootDir.resolve(role).resolve(String.valueOf(user.getId()));
        try {
            Files.createDirectories(targetDir);
            Path target = targetDir.resolve("photo." + ext);
            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/" + role + "/" + user.getId() + "/photo." + ext;
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Could not store the uploaded file");
        }
    }

    private void deleteExistingPhoto(String photoPath) {
        if (photoPath == null || !photoPath.startsWith("/uploads/")) {
            return;
        }
        try {
            Path old = rootDir.resolve(photoPath.substring("/uploads/".length())).normalize();
            if (old.startsWith(rootDir) && Files.exists(old)) {
                Files.deleteIfExists(old);
            }
        } catch (IOException | IllegalArgumentException ignored) {
            // best-effort cleanup of the previous photo
        }
    }

    public Path getRootDir() {
        return rootDir;
    }
}
