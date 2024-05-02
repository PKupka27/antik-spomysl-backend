package cz.antik.newsletter.controller;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.*;
import com.fasterxml.jackson.core.JsonProcessingException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.ReservationRepository;
import cz.antik.newsletter.service.ImportService;
import cz.antik.newsletter.service.ProductService;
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

    @Autowired
    ProductService productService;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    private AmazonS3 amazonS3Client;

    @Value("${application.bucket.name}")
    private String bucketName;

//    @GetMapping("/import")
//    public List<Product> importData() throws JsonProcessingException {
//        List<String> allImages = productRepository.findAll().stream().flatMap(productDAO -> {
//            List<String> images = new ArrayList<>();
//            images.add(productDAO.getProductImageUrl());
//            if(productDAO.getOtherImagesUrl() != null) {
//                images.addAll(productDAO.getOtherImagesUrl());
//            }
//
//            return images.stream();
//        }).map(s -> s.replace("https://antik-pictures.s3.eu-north-1.amazonaws.com/", ""))
//                .collect(Collectors.toList());
//
//        String nextContinuationToken = null;
//        long totalObjects = 0;
//
//        do {
//            ListObjectsV2Request requestBuilder = new ListObjectsV2Request()
//                    .withBucketName(bucketName)
//                    .withContinuationToken(nextContinuationToken);
//
//            ListObjectsV2Result response = amazonS3Client.listObjectsV2(requestBuilder);
//
//            List<DeleteObjectRequest> unused =  response.getObjectSummaries().stream()
//                    .filter(s -> !s.getKey().contains("slide"))
//                    .filter(s -> !s.getKey().contains("logo"))
//                    .filter(s -> !s.getKey().contains("transparent"))
//                    .filter(s -> !s.getKey().contains("antik"))
//                    .filter(s -> !s.getKey().contains("prodejna"))
//                    .filter(s -> !s.getKey().contains("kolotoc"))
//                    .filter(s -> !allImages.contains(s.getKey()))
//                    .map(s3ObjectSummary -> new DeleteObjectRequest(s3ObjectSummary.getBucketName(), s3ObjectSummary.getKey()))
//
//                    .collect(Collectors.toList());
//
//            if(!unused.isEmpty()) {
//                nextContinuationToken = response.getNextContinuationToken();
//
//            }
//
//            unused.forEach(deleteObjectRequest -> {
//                amazonS3Client.deleteObject(deleteObjectRequest);
//            });
//
//            nextContinuationToken = response.getNextContinuationToken();
//        } while (nextContinuationToken != null);
//
//
//        return Collections.emptyList();
//    }

    @GetMapping("/play")
    public List<ProductDAO> importData1() throws JsonProcessingException {
//        Category cat = categoryRepository.findByTitle("Sochy").get(0);
//
//        // New category
//        Category newCat = new Category();
//        newCat.setTitle("Poháry");
//        newCat.setParentId(cat.getId());
//
//        cat.getSubcategories().add(newCat);
//        categoryRepository.save(newCat);
//        categoryRepository.save(cat);

        // Change of title
//        Category cat = categoryRepository.findByTitle("Porcelán, keramika, sklo").get(0);

//
//        cat.setTitle("vázy, žardiniéry");
//
//        Category main = categoryRepository.findById(cat.getParentId()).get();
//        main.getSubcategories().stream().filter(category -> category.getTitle().equals("vázy")).forEach(category -> category.setTitle("vázy, žardiniéry"));
//
//        categoryRepository.save(cat);
//        categoryRepository.save(main);

        return List.of();
    }


}
