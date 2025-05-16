package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    Product toDTO(ProductDAO productDAO);
    ProductDAO toDAO(Product product);
}