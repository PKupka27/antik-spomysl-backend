package cz.antik.newsletter.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.upload.PresignUploadRequest;
import cz.antik.newsletter.model.upload.PresignUploadResponse;
import cz.antik.newsletter.service.upload.UploadPresignService;

import lombok.RequiredArgsConstructor;

/**
 * Vydává presigned PUT URL do S3, aby admin nepotřeboval AWS klíče.
 * Klíč objektu generuje server; klient pošle PUT na uploadUrl s hlavičkami z odpovědi.
 */
@RestController
@RequestMapping("/api/uploads")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UploadPresignController {

    private final UploadPresignService uploadPresignService;

    @PostMapping("/presign")
    public PresignUploadResponse presign(@RequestBody PresignUploadRequest request) {
        return uploadPresignService.presign(request);
    }
}
