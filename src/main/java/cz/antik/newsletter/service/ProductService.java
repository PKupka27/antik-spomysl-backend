package cz.antik.newsletter.service;

import cz.antik.newsletter.model.Product;

import java.util.List;


public interface ProductService {

    List<Product> getNewProducts();

    List<Product> addNewProducts(List<Product> products);

    List<Product> findProductByCategory(String category);
}
