package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;

@Service
public class ProductServiceImpl implements ProductService {

    ProductRepository productRepository;

    CategoryRepository categoryRepository;

    private ModelMapper modelMapper;

    public ProductServiceImpl(ProductRepository productRepository, CategoryRepository categoryRepository, ModelMapper modelMapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.modelMapper = modelMapper;
    }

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
        List<ProductDAO> productDAOS = products.stream().map(product -> convertDTOtoEntity(product)).collect(Collectors.toList());
        productRepository.saveAll(productDAOS);
        return products;
    }

    @Override
    public List<Product> findProductByCategory(String category) {
        return productRepository.findByCategory(category).stream()
                .map(p -> convertEntityToDTO(p))
                .collect(Collectors.toList());
    }

    @Override
    public Product findByCustomId(String customId) {
        ProductDAO productDAO = productRepository.findByCustomId(customId);
        Product resultProduct = convertEntityToDTO(productDAO);
        resultProduct.setSimilarproducts(productRepository.findFirst6ByOrderByDateCreatedDescCategory(resultProduct.getCategories().get(0)).stream()
                                             .map(productDAO1 -> convertEntityToDTO(productDAO1)).collect(Collectors.toList()));
        return resultProduct;
    }

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size) {
        try {
            List<ProductDAO> products = new ArrayList<ProductDAO>();
            Pageable paging = PageRequest.of(page, size);

            Page<ProductDAO> pageTuts;
            if (searchedValue == null) {
                pageTuts = productRepository.findByOrderByDateCreatedDesc(paging);
            } else {
                pageTuts = getData(searchType,searchedValue,paging);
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

    private Page<ProductDAO> getData(String searchType, String searchedValue, Pageable paging){
            switch (searchType) {
                case "fulltext":
                    return productRepository.findByNameOrId(searchedValue, paging);
                case "category":
                    return productRepository.findByCategory(searchedValue, paging);
                case "subcategory":
                    return productRepository.findBySubCategory(searchedValue, paging);
                case "status":
                    return productRepository.findByStatus(ProductStatus.valueOf(searchedValue), paging);
                default:
                    return productRepository.findByOrderByDateCreatedDesc(paging);
            }
    }

    @Override
    public List<Product> getNewestProducts() {
        return productRepository.findFirst6ByOrderByDateCreatedDesc().stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getSimilarProducts(String category) {
        return productRepository.findFirst6ByOrderByDateCreatedDescCategory(category).stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getProductForNews() {
        return productRepository.findNewsProducts(Instant.now().minus(7L, ChronoUnit.DAYS),Instant.now()).stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getProductForNewsByCategory(String category) {
       return productRepository.findNewsProductsByCategory(Instant.now().minus(7L, ChronoUnit.DAYS),Instant.now(), category).stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }


    private Product convertEntityToDTO(ProductDAO productDAO) {
        Product dto = modelMapper.map(productDAO, Product.class);
        return dto;
    }

    private ProductDAO convertDTOtoEntity(Product product) {
        ProductDAO dao = modelMapper.map(product, ProductDAO.class);
        return dao;
    }



}
