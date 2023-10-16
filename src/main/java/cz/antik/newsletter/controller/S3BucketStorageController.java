package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import cz.antik.newsletter.model.FileUploadResponse;
import cz.antik.newsletter.service.S3BucketStorageService;

@RestController
@RequestMapping("/upload")
public class S3BucketStorageController extends BaseController {
    @Autowired
    S3BucketStorageService service;

//    @GetMapping("/list/files")
//    public ResponseEntity<List<String>> getListOfFiles() {
//        return new ResponseEntity<>(service.listFiles(), HttpStatus.OK);
//    }

    @PostMapping("/file")
    public ResponseEntity<FileUploadResponse> uploadFile(@RequestParam("fileName") String fileName,
                                                         @RequestParam("file") MultipartFile file) {
        return new ResponseEntity<>(service.uploadFile(fileName, file), HttpStatus.OK);
    }
}
