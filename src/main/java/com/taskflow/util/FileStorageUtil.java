package com.taskflow.util;

import com.taskflow.exception.BadRequestException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

public final class FileStorageUtil {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
        "pdf", "png", "jpg", "jpeg", "gif", "webp", "txt", "md", "csv", "doc", "docx", "xls", "xlsx"
    );

    private FileStorageUtil() {
    }

    public static String sanitizeAndValidateFilename(MultipartFile file, long maxSizeBytes) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a non-empty file to upload.");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BadRequestException("File exceeds maximum allowed size of " + (maxSizeBytes / (1024 * 1024)) + "MB.");
        }
        String rawName = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "file");
        if (rawName.contains("..")) {
            throw new BadRequestException("Invalid filename.");
        }
        String baseName = Paths.get(rawName).getFileName().toString();
        int dotIdx = baseName.lastIndexOf('.');
        String ext = dotIdx > 0 ? baseName.substring(dotIdx + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("Unsupported file type. Allowed: " + String.join(", ", ALLOWED_EXTENSIONS));
        }
        return baseName;
    }

    public static String storeFile(MultipartFile file, String uploadDir, Long userId, String cleanName) throws IOException {
        Path root = Paths.get(uploadDir, "user-" + userId).toAbsolutePath().normalize();
        Files.createDirectories(root);

        int dotIdx = cleanName.lastIndexOf('.');
        String ext = dotIdx > 0 ? cleanName.substring(dotIdx) : "";
        String storedName = UUID.randomUUID() + ext;
        Path target = root.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw new BadRequestException("Invalid file storage path.");
        }
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return target.toString();
    }

    public static Resource loadAsResource(String storagePath, String uploadDir) throws IOException {
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path filePath = Paths.get(storagePath).toAbsolutePath().normalize();
        if (!filePath.startsWith(root) || !Files.exists(filePath)) {
            throw new BadRequestException("Attachment file could not be found.");
        }
        return new UrlResource(filePath.toUri());
    }

    public static void deleteIfExists(String storagePath) {
        try {
            Files.deleteIfExists(Paths.get(storagePath));
        } catch (IOException ignored) {
        }
    }
}
