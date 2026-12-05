package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.entity.StoredFile;
import com.example.demo.repository.StoredFileRepository;
import com.example.demo.security.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileService {

    public static final long MAX_BYTES = 5L * 1024 * 1024;

    /** type -> allowed content types */
    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "resume", Set.of("application/pdf"),
            "profile", Set.of("image/jpeg", "image/png", "image/webp"));

    private static final Map<String, String> EXT = Map.of(
            "application/pdf", "pdf", "image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

    private final StoredFileRepository files;

    public FileService(StoredFileRepository files) {
        this.files = files;
    }

    static boolean magicMatches(byte[] b, String contentType) {
        if (b.length < 12) return false;
        return switch (contentType) {
            case "application/pdf" -> b[0] == 0x25 && b[1] == 0x50 && b[2] == 0x44 && b[3] == 0x46; // %PDF
            case "image/jpeg" -> (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
            case "image/png" -> (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47;
            case "image/webp" -> b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
            default -> false;
        };
    }

    @Transactional
    public Map<String, String> upload(AuthPrincipal me, MultipartFile file, String rawType) {
        String type = rawType == null ? "" : rawType.trim().toLowerCase();
        Set<String> allowed = ALLOWED.get(type);
        if (allowed == null) throw ApiException.badRequest("Invalid upload type");
        if (file == null || file.isEmpty()) throw ApiException.badRequest("File is empty");
        if (file.getSize() > MAX_BYTES) throw ApiException.badRequest("File is too large (max 5 MB)");
        String ct = file.getContentType();
        if (ct == null || !allowed.contains(ct)) {
            throw ApiException.badRequest("resume".equals(type) ? "Resume must be a PDF" : "Image must be JPG, PNG or WEBP");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("Upload failed");
        }
        if (!magicMatches(bytes, ct)) throw ApiException.badRequest("File content does not match its type");

        String key = UUID.randomUUID().toString().replace("-", "") + "." + EXT.get(ct);
        StoredFile f = new StoredFile();
        f.setFileKey(key);
        f.setType(type);
        f.setContentType(ct);
        String name = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        f.setOriginalName(name.replaceAll("[^A-Za-z0-9._-]", "_").substring(0, Math.min(name.length(), 200)));
        f.setSize(bytes.length);
        f.setData(bytes);
        f.setOwnerRole(me.role());
        f.setOwnerId(me.id());
        files.save(f);
        return Map.of("url", "/api/files/" + type + "/" + key, "fileName", key);
    }

    @Transactional(readOnly = true)
    public StoredFile get(String type, String key) {
        StoredFile f = files.findById(key).orElseThrow(() -> ApiException.notFound("File not found"));
        if (!f.getType().equals(type)) throw ApiException.notFound("File not found");
        f.getData(); // initialize lazy content inside the transaction
        return f;
    }
}
