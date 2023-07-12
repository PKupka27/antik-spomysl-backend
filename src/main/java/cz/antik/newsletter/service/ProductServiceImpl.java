package cz.antik.newsletter.service;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ProductServiceImpl implements ProductService {

    @Autowired
    ProductRepository productRepository;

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
                                productDAO.getCategory(),
                                productDAO.getCustomId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Product> addNewProducts(List<Product> products) {
        List<ProductDAO> productDAOS = products.stream().map(product -> new ProductDAO(null, product.getTitle(),
                product.getPrice(), product.getLinkToProduct(), product.getProductImageUrl(), product.getCategory())).collect(Collectors.toList());
        List<ProductDAO> resultList = productRepository.saveAll(productDAOS);
        return products;
    }

    @Override
    public List<Product> findProductByCategory(String category) {
        return productRepository.findByCategory(category).stream()
                .map(p -> new Product(p.getTitle(), p.getPrice(), p.getLinkToProduct(),
                        p.getProductImageUrl(), p.getCategory(), p.getCustomId()))
                .collect(Collectors.toList());
    }

    @Override
    public Product findByCustomId(String customId) {
        ProductDAO productDAO = productRepository.findByCustomId(customId);
        return new Product(productDAO.getTitle(), productDAO.getPrice(), productDAO.getLinkToProduct(), productDAO.getProductImageUrl(),
                productDAO.getCategory(), productDAO.getCustomId());
    }

    @Override
    public Page<ProductDAO> findAll(Pageable paging) {
        return productRepository.findAll(paging);
    }

    @Override
    public Page<ProductDAO> findByNameOrId(String customIdOrTitle, Pageable paging) {
        return productRepository.findByNameOrId(customIdOrTitle, paging);
    }

    @Override
    public ResponseEntity<Map<String, Object>> getByCustomIdOrTitle(String customIdOrTitle, int page, int size) {
        try {
            List<ProductDAO> products = new ArrayList<ProductDAO>();
            Pageable paging = PageRequest.of(page, size);

            Page<ProductDAO> pageTuts;
            if (customIdOrTitle == null) {
                pageTuts = productRepository.findAll(paging);
            } else {
                pageTuts = productRepository.findByNameOrId(customIdOrTitle, paging);
            }
            products = pageTuts.getContent();

            Map<String, Object> response = new HashMap<>();
            response.put("products", products);
            response.put("currentPage", pageTuts.getNumber());
            response.put("totalItems", pageTuts.getTotalElements());
            response.put("totalPages", pageTuts.getTotalPages());

            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(null, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }


}
