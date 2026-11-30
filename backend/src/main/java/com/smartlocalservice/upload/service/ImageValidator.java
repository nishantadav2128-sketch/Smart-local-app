package com.smartlocalservice.upload.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Set;

/**
 * Upload validation per lld.md §6.5/§3.9: extension allow-list, content-sniffed
 * MIME (not client header), 5 MB cap, decode sanity for JPEG/PNG.
 */
@Component
public class ImageValidator {

    public static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    public void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_CORRUPT, "Uploaded file is empty");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "File exceeds the 5 MB limit");
        }

        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ErrorCode.INVALID_FILE_TYPE,
                    "Only JPEG, PNG or WebP images are allowed");
        }

        byte[] head = readHeader(file);
        String sniffed = sniffMime(head);
        if (sniffed == null) {
            throw new BusinessException(ErrorCode.INVALID_FILE_TYPE,
                    "File content is not a supported image");
        }

        if ("image/webp".equals(sniffed)) {
            return; // magic bytes verified; JDK ImageIO cannot decode WebP
        }
        try (InputStream in = file.getInputStream()) {
            if (ImageIO.read(in) == null) {
                throw new BusinessException(ErrorCode.FILE_CORRUPT, "Image could not be decoded");
            }
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_CORRUPT, "Image could not be read");
        }
    }

    /** Extension-normalized storage extension derived from sniffed content. */
    public String storageExtension(MultipartFile file) {
        byte[] head = readHeader(file);
        return switch (sniffMime(head)) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> throw new BusinessException(ErrorCode.INVALID_FILE_TYPE,
                    "File content is not a supported image");
        };
    }

    private byte[] readHeader(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(16);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_CORRUPT, "Image could not be read");
        }
    }

    private String sniffMime(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
