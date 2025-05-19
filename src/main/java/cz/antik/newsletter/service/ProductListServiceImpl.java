package cz.antik.newsletter.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.ProductListDAO;
import cz.antik.newsletter.model.ProductListDTO;
import cz.antik.newsletter.model.mappers.ProductListMapper;
import cz.antik.newsletter.repository.ProductListRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductListServiceImpl implements ProductListService {

    private final ProductListRepository productListRepository;

    private final ProductService productService;

    private final ProductListMapper productListMapper;

    private final GoogleDocsService googleDocsService;

    public ProductListDTO convertToDTO(ProductListDAO productListDAO) {
        return productListMapper.toDTO(productListDAO);
    }

    public ProductListDAO convertToDAO(ProductListDTO productListDTO) {
        return productListMapper.toDAO(productListDTO);
    }


    @Override
    public ProductListDTO save(ProductListDTO productListDTO) {
        productListDTO.setProducts(productListDTO.getProducts().stream()
                                       .map(product -> productService.findByCustomId(product.getCustomId()))
                                       .collect(Collectors.toList()));

        var result = productListRepository.save(convertToDAO(productListDTO));

        return convertToDTO(result);
    }

    @Override
    public List<ProductListDTO> getAllProductLists() {
        return productListRepository.findAll().stream()
            .map(productListDAO -> productListMapper.toDTO(productListDAO)).collect(Collectors.toList());
    }

    @Override
    public void generateGoogleDocument(String id) {
        var result = convertToDTO(productListRepository.findById(id).get());
        try {
            googleDocsService.createProductCatalog(result.getProducts());
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, String.format("Error"));
        }
    }
}