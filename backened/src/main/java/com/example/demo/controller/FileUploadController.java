package com.example.demo.controller;

import com.example.demo.entity.StoredFile;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.FileService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/files")
public class FileUploadController {

    private final FileService files;

    public FileUploadController(FileService files) {
        this.files = files;
    }

    @PostMapping("/upload")
    public Map<String, String> upload(@AuthenticationPrincipal AuthPrincipal me,
                                      @RequestParam("file") MultipartFile file,
                                      @RequestParam("type") String type) {
        return files.upload(me, file, type);
    }

    /** Public by unguessable key: these files are linked from public profiles. */
    @GetMapping("/{type}/{key:[a-f0-9]{32}[.][a-z]{3,4}}")
    public ResponseEntity<byte[]> get(@PathVariable String type, @PathVariable String key) {
        StoredFile f = files.get(type, key);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(f.getOriginalName()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic())
                .body(f.getData());
    }
}
