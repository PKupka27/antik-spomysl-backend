package cz.antik.newsletter.controller;

import com.fasterxml.jackson.core.JsonProcessingException;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.service.ImportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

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

    @Autowired
    ProductRepository productRepository;

    @GetMapping("/import")
    public List<Product> importData() throws JsonProcessingException {
        return Collections.emptyList();
    }

    @GetMapping("/play")
    public List<ProductDAO> importData1() throws JsonProcessingException {
        return List.of();
    }
}
