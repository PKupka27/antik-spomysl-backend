package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.service.SampleDataService;

@RestController
@RequestMapping("/sample")
public class SampleDateController {

    @Autowired
    SampleDataService sampleDataService;

    @GetMapping
    public void createSampleData() {
//        sampleDataService.createThousandsOfProducts();
    }
}
