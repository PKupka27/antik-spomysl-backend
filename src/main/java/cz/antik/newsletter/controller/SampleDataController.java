package cz.antik.newsletter.controller;

import com.fasterxml.jackson.core.JsonProcessingException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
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

    @GetMapping("/import")
    public List<Product> importData() throws JsonProcessingException {
        return Collections.emptyList();
    }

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
