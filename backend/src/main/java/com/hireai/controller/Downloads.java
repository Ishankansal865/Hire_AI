package com.hireai.controller;

import com.hireai.service.ApplicationService.ResumeFile;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/** Builds a file-download response with a safe, properly encoded file name. */
final class Downloads {

    private Downloads() {}

    static ResponseEntity<Resource> attachment(ResumeFile file) {
        String name = file.fileName() == null || file.fileName().isBlank() ? "resume" : file.fileName();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(file.resource());
    }
}
