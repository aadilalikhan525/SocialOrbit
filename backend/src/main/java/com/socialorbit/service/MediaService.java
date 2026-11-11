package com.socialorbit.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.socialorbit.dto.MediaUploadResponse;
import com.socialorbit.entity.User;
import com.socialorbit.exception.BadRequestException;
import com.socialorbit.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class MediaService {

    private final Cloudinary cloudinary;
    private final Path rootLocation;
    private final long maxFileSizeBytes;
    private final long maxFileSizeMb;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;

    private static final Pattern SAFE_FILENAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+\\.(jpg|jpeg|png|webp)$", Pattern.CASE_INSENSITIVE);

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
        "image/jpeg",
        "image/png",
        "image/webp"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
        "jpg",
        "jpeg",
        "png",
        "webp"
    );

    public MediaService(
            Cloudinary cloudinary,
            @Value("${app.storage.upload-dir:${user.home}/.socialorbit/uploads}") String uploadDir,
            @Value("${app.storage.max-file-size-mb:10}") long maxFileSizeMb,
            @Value("${app.cloudinary.cloud-name:${CLOUDINARY_CLOUD_NAME:}}") String cloudName,
            @Value("${app.cloudinary.api-key:${CLOUDINARY_API_KEY:}}") String apiKey,
            @Value("${app.cloudinary.api-secret:${CLOUDINARY_API_SECRET:}}") String apiSecret) {
        this.cloudinary = cloudinary;
        this.rootLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.maxFileSizeMb = maxFileSizeMb > 0 ? maxFileSizeMb : 10;
        this.maxFileSizeBytes = this.maxFileSizeMb * 1024 * 1024;
        this.cloudName = cloudName != null ? cloudName.trim() : "";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.apiSecret = apiSecret != null ? apiSecret.trim() : "";
        initStorage();
    }

    private void initStorage() {
        try {
            Files.createDirectories(rootLocation);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize storage directory: " + rootLocation, e);
        }
    }

    private void ensureCloudinaryConfigured() {
        if (cloudName.isEmpty() || apiKey.isEmpty() || apiSecret.isEmpty() ||
            cloudName.equalsIgnoreCase("your_cloudinary_cloud_name")) {
            throw new BadRequestException("Cloudinary is not configured. Please set CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET in the environment.");
        }
    }

    public MediaUploadResponse upload(MultipartFile file, User user) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded image cannot be empty.");
        }

        if (file.getSize() > maxFileSizeBytes) {
            throw new BadRequestException("File size exceeds maximum allowed limit of " + maxFileSizeMb + "MB.");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = extractExtension(originalFilename);
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("Unsupported file extension. Allowed formats: JPG, JPEG, PNG, WEBP.");
        }

        String rawContentType = file.getContentType();
        String contentType = rawContentType != null ? rawContentType.toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BadRequestException("Unsupported file type (" + contentType + "). Allowed formats: JPG, PNG, WEBP.");
        }

        validateMagicBytes(file, extension);
        ensureCloudinaryConfigured();

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> uploadResult = (Map<String, Object>) cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                    "resource_type", "image",
                    "folder", "socialorbit/posts"
                )
            );

            if (uploadResult == null || uploadResult.isEmpty()) {
                throw new BadRequestException("Cloudinary returned an empty response on image upload.");
            }

            String secureUrl = (String) uploadResult.get("secure_url");
            if (secureUrl == null || !secureUrl.startsWith("https://")) {
                throw new BadRequestException("Cloudinary upload failed: did not return a valid HTTPS secure_url.");
            }

            String publicId = (String) uploadResult.get("public_id");
            if (publicId == null || publicId.isBlank()) {
                publicId = UUID.randomUUID().toString().replace("-", "");
            }

            return new MediaUploadResponse(secureUrl, publicId, file.getSize(), contentType);
        } catch (BadRequestException bre) {
            throw bre;
        } catch (Exception ex) {
            String safeMsg = ex.getMessage() != null ? ex.getMessage() : "Cloudinary communication failure";
            safeMsg = safeMsg.replaceAll("(?i)(api[_-]?secret|api[_-]?key|bearer|token)[:=]\\s*['\"]?[a-z0-9_\\-]+", "[REDACTED]");
            throw new BadRequestException("Failed to upload image to Cloudinary: " + safeMsg);
        }
    }

    public Resource loadAsResource(String filename) {
        if (filename == null || !SAFE_FILENAME_PATTERN.matcher(filename).matches()) {
            throw new BadRequestException("Invalid filename pattern.");
        }

        try {
            Path file = rootLocation.resolve(filename).normalize();
            if (!file.startsWith(rootLocation)) {
                throw new BadRequestException("Security violation: path traversal detected.");
            }

            if (!Files.exists(file) || !Files.isReadable(file)) {
                throw new ResourceNotFoundException("Media not found: " + filename);
            }

            Resource resource = new UrlResource(file.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("Media not readable: " + filename);
            }
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("Media not found: " + filename);
        }
    }

    public String determineContentType(String filename) {
        if (filename == null) return "application/octet-stream";
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        } else if (lower.endsWith(".png")) {
            return "image/png";
        } else if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return "application/octet-stream";
    }

    private void validateMagicBytes(MultipartFile file, String extension) {
        byte[] header = new byte[12];
        try (InputStream is = file.getInputStream()) {
            int read = is.read(header);
            if (read < 4) {
                throw new BadRequestException("Corrupted image file: header is too short.");
            }
        } catch (IOException e) {
            throw new BadRequestException("Unable to read image header for verification.");
        }

        String ext = extension.toLowerCase(Locale.ROOT);
        boolean valid = false;

        // JPEG: FF D8 FF
        if (ext.equals("jpg") || ext.equals("jpeg")) {
            valid = (header[0] == (byte) 0xFF && header[1] == (byte) 0xD8 && header[2] == (byte) 0xFF);
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        else if (ext.equals("png")) {
            valid = (header[0] == (byte) 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47);
        }
        // WEBP: RIFF....WEBP (bytes 0-3 == 'RIFF', bytes 8-11 == 'WEBP')
        else if (ext.equals("webp")) {
            valid = (header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F' &&
                     header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P');
        }

        if (!valid) {
            throw new BadRequestException("Image content does not match the declared " + extension.toUpperCase(Locale.ROOT) + " format.");
        }
    }

    private String extractExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return null;
        }
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex == -1 || dotIndex == filename.length() - 1) {
            return null;
        }
        return filename.substring(dotIndex + 1);
    }

    private String normalizeExtension(String ext) {
        String lower = ext.toLowerCase(Locale.ROOT);
        if ("jpeg".equals(lower)) {
            return "jpg";
        }
        return lower;
    }
}
