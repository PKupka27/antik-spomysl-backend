package cz.antik.newsletter.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import cz.antik.newsletter.service.ImportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.service.S3BucketStorageService;
import cz.antik.newsletter.service.SampleDataService;

@RestController
@RequestMapping("/sample")
public class SampleDataController {

    @Autowired
    SampleDataService sampleDataService;

    @Autowired
    S3BucketStorageService service;

    @Autowired
    ImportService importService;

    @GetMapping
    public void createSampleData() {
//        sampleDataService.createThousandsOfProducts();
    }

    @GetMapping("/import")
    public void importData() throws JsonProcessingException {
        importService.importProducts();
    }

//    @GetMapping("/download")
//    public String test() throws IOException {
//        return service.downloadImage("");
//    }
}
