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

    @GetMapping
    public void createSampleData() {
//        sampleDataService.createThousandsOfProducts();
    }

    @GetMapping("/import")
    public List<Product> importData() throws JsonProcessingException {
//        importService.importProducts();
//        importService.updateProducts();
//        sampleDataService.transferSubscribers();
        return Collections.emptyList();
    }

//    @GetMapping("/play")
//    public List<ProductDAO> importData1() throws JsonProcessingException {
////        sampleDataService.test();
//        List<ProductDAO> productDAOS = productRepository.findAll()
//            .stream()
//            .filter(Objects::nonNull)
//            .filter(productDAO -> Objects.nonNull(productDAO.getCustomId()))
//            .filter(productDAO -> productDAO.getCustomId().contains("/"))
//            .map(productDAO -> {
//                ProductDAO productDAO1 = productDAO;
//                productDAO1.setCustomId(productDAO.getCustomId().replace("/", "-"));
//                return productDAO1;
//            })
//            .collect(Collectors.toList());
//        productRepository.saveAll(productDAOS);
//        return productDAOS;
//    }

//    @GetMapping("/download")
//    public String test() throws IOException {
//        return service.downloadImage("");
//    }
}
