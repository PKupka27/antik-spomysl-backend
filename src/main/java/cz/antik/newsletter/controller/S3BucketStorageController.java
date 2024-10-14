package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.FileUploadResponse;
import cz.antik.newsletter.service.S3BucketStorageService;

@RestController
@RequestMapping("/upload")
public class S3BucketStorageController extends BaseController {
    @Autowired
    S3BucketStorageService service;

    @PostMapping("/file")
    public ResponseEntity<FileUploadResponse> uploadFile(@RequestParam("fileName") String fileName,
                                                         @RequestParam("file") MultipartFile file,
                                                         @RequestParam("customId") String customId
    ) {
        return new ResponseEntity<>(service.uploadFile(fileName, file, customId), HttpStatus.OK);
    }
}
