package cz.antik.newsletter.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;

public interface ProductRepositoryCustom {
    Page<ProductDAO> search(ProductFilterRequest filter, Pageable pageable, Sort sort);
}