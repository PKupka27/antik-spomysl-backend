package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.ProductListDTO;

public interface ProductListService {

    ProductListDTO save(ProductListDTO productListDTO);

    List<ProductListDTO> getAllProductLists();

    ProductListDTO generateGoogleDocument(String id);

    void deleteProductList(String id);
}