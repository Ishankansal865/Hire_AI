package com.hireai.service;

import com.hireai.exception.ApiException;
import com.hireai.config.HireAiProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Stores uploaded resumes on local disk under {@code hireai.storage.resume-dir}.
 * Files are saved under a random name; callers keep that name and resolve it later.
 * Swap this class for an S3/GCS implementation in production.
 */
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "doc", "docx", "txt", "rtf", "odt");

    private final Path root;

    public FileStorageService(HireAiProperties properties) {
        String dir = properties.storage() != null && StringUtils.hasText(properties.storage().resumeDir())
                ? properties.storage().resumeDir() : "./storage/resumes";
        this.root = Path.of(dir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create resume storage directory " + root, e);
        }
    }

    /** Saves the upload and returns the stored file name (not a full path). */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Resume file is required");

        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String ext = StringUtils.getFilenameExtension(original);
        ext = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw ApiException.badRequest("Unsupported resume type. Allowed: " + String.join(", ", ALLOWED_EXTENSIONS));
        }

        String storedName = UUID.randomUUID() + "." + ext;
        Path target = resolve(storedName);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store resume", e);
        }
        return storedName;
    }

    /** Resolves a stored file name to its path, refusing anything outside the storage directory. */
    public Path resolve(String storedName) {
        if (!StringUtils.hasText(storedName)) throw ApiException.badRequest("No file stored");
        Path path = root.resolve(storedName).normalize();
        if (!path.startsWith(root)) throw ApiException.badRequest("Invalid file name");
        return path;
    }
}
