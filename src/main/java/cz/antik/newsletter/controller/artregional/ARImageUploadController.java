package cz.antik.newsletter.controller.artregional;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.service.artregional.ARImageUploadService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ARImageUploadController extends BaseController {

    private final ARImageUploadService s3Service;

    @GetMapping("/generate-presigned-url")
    public String generatePresignedUrl(@RequestParam String fileName) {
        return s3Service.generatePresignedUrl(fileName);
    }
}