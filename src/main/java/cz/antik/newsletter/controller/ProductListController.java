package cz.antik.newsletter.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.ProductListDTO;
import cz.antik.newsletter.service.ProductListService;
import cz.antik.newsletter.service.ScannerPasswordService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/product-lists")
@RequiredArgsConstructor
public class ProductListController extends BaseController {

    private final ProductListService productListService;

    private final ScannerPasswordService scannerPasswordService;

    @PostMapping
    public ProductListDTO saveProductList(@RequestBody ProductListDTO productListDTO) {
//        if(scannerPasswordService.findNewestScannerPassword().getPassword().equals(productListDTO.getPassword())) {
        return productListService.save(productListDTO);
//        } else {
//            throw new ApiException(HttpStatus.UNAUTHORIZED, "Password is not correct");
//        }
    }

    @GetMapping
    public List<ProductListDTO> getAllProductList() {
        return productListService.getAllProductLists();
    }

    @PostMapping("/{id}/generate")
    public void generateProductList(@PathVariable String id) {
        productListService.generateGoogleDocument(id);
    }
}