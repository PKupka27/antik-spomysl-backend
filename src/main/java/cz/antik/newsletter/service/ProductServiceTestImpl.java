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

    private List<Product> newProducts = new ArrayList<Product>() {{
        add(new Product("testProd1", 15000L, "https://www.antik-spomysl.cz/produkt/stolek-46/", "https://www.antik-spomysl.cz/wp-content/uploads/2023/03/IMG_4108-353x470.jpg"));
        add(new Product("testProd2", 3500L, "https://www.antik-spomysl.cz/produkt/stolek-46/", "https://www.antik-spomysl.cz/wp-content/uploads/2023/03/IMG_4106-353x470.jpg"));
        add(new Product("testProd3", 4500L, "https://www.antik-spomysl.cz/produkt/stolek-46/", "https://www.antik-spomysl.cz/wp-content/uploads/2022/11/DSC_0020-1-470x313.jpg"));
        add(new Product("testProd4", 1000L, "https://www.antik-spomysl.cz/produkt/stolek-46/", "https://www.antik-spomysl.cz/wp-content/uploads/2022/04/20220420_153741-130x165.jpg"));
    }};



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
                                productDAO.getProductImageUrl()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Product> addNewProducts(List<Product> products) {
        List<ProductDAO> productDAOS = products.stream().map(product -> new ProductDAO(product.getTitle(),
                product.getPrice(), product.getLinkToProduct(), product.getProductImageUrl())).collect(Collectors.toList());
        List<ProductDAO> resultList = productRepository.saveAll(productDAOS);
        return products;
    }


}
