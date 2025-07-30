package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.ProductListDAO;
import cz.antik.newsletter.model.antik.ProductListDTO;
import cz.antik.newsletter.model.mappers.ProductListMapper;
import cz.antik.newsletter.repository.ProductListRepository;
import cz.antik.newsletter.service.GoogleDocsService;
import cz.antik.newsletter.service.artregional.ARMotiveServiceImpl;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductListServiceImpl implements ProductListService {

    Logger logger = LoggerFactory.getLogger(ARMotiveServiceImpl.class);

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
    public ProductListDTO generateGoogleDocument(String id) {
        var foundProductList = productListRepository.findById(id);
        if (foundProductList.isPresent()) {
            String docUrl;
            var dao = foundProductList.get();
            try {
                docUrl = googleDocsService.createProductCatalog(convertToDTO(dao).getProducts(), dao.getName());
            } catch (Exception e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, String.format("Error while creating product catalog %s", e.getMessage()));
            }
            dao.setGeneratedDocUrl(docUrl);
            return convertToDTO(productListRepository.save(dao));
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Product list with id %s not found", id));
        }
    }

    @Override
    public void deleteProductList(String id) {
        Optional<ProductListDAO> productListDAO = productListRepository.findById(id);
        if(productListDAO.isPresent()) {
            productListRepository.deleteById(id);
        } else {
            logger.info("Product list with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Product list with id: %s does not exist", id));
        }
    }
}