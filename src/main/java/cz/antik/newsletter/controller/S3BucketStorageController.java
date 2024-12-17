package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.FileUploadResponse;
import cz.antik.newsletter.service.S3BucketStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/upload")
@Slf4j
@RequiredArgsConstructor
public class S3BucketStorageController extends BaseController {

    private final S3BucketStorageService service;

    @PostMapping("/file")
    public ResponseEntity<FileUploadResponse> uploadFile(@RequestParam("fileName") String fileName,
                                                         @RequestParam("file") MultipartFile file,
                                                         @RequestParam("customId") String customId
    ) {
        return new ResponseEntity<>(service.uploadFile(fileName, file, customId), HttpStatus.OK);
    }

    @PostMapping("/files")
    public ResponseEntity<List<FileUploadResponse>> uploadFiles(
        @RequestParam("customId") String customId,
        @RequestParam("files") List<MultipartFile> files) {

        List<FileUploadResponse> responses = files.stream()
            .map(file -> {
                log.info("Uploading file: {}", file.getName());
                return service.uploadFile(file.getName(), file, customId);
            })
            .collect(Collectors.toList());

        log.info("Uploading files: {}", responses);
        return new ResponseEntity<>(responses, HttpStatus.OK);
    }
}