package cz.antik.newsletter.service;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProductServiceTestImpl implements ProductService {

    @Autowired
    ProductRepository productRepository;



//    public List<Product> getNewProducts() {
//        Product p = newProducts.get(0);
//        ProductDAO productDAO =  new ProductDAO(p.getTitle(), p.getPrice(), p.getLinkToProduct(), p.getProductImageUrl());
//        productRepository.save(productDAO);
//        return newProducts;
//    }

    @Override
    public List<Product> getNewProducts() {
        return productRepository.findAll()
                .stream()
                .map(productDAO ->
                        new Product(
                                productDAO.getTitle(),
                                productDAO.getPrice(),
                                productDAO.getLinkToProduct(),
                                productDAO.getProductImageUrl(),
                                productDAO.getCategory()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Product> addNewProducts(List<Product> products) {
        List<ProductDAO> productDAOS = products.stream().map(product -> new ProductDAO(product.getTitle(),
                product.getPrice(), product.getLinkToProduct(), product.getProductImageUrl(), product.getCategory())).collect(Collectors.toList());
        List<ProductDAO> resultList = productRepository.saveAll(productDAOS);
        return products;
    }

    @Override
    public List<Product> findProductByCategory(String category) {
        return productRepository.findByCategory(category).stream()
                .map(p -> new Product(p.getTitle(), p.getPrice(), p.getLinkToProduct(),
                        p.getProductImageUrl(), p.getCategory()))
                .collect(Collectors.toList());
    }


}
