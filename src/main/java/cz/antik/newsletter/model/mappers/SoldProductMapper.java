package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.SoldProduct;
import cz.antik.newsletter.model.SoldProductDTO;

@Mapper(componentModel = "spring")
public interface SoldProductMapper {
    SoldProduct toDTOFromProduct(ProductDAO productDAO);
    ProductDAO toDAOFromProduct(SoldProduct product);

    SoldProductDTO toDTO(SoldProduct productDAO);
    SoldProduct toDAO(SoldProductDTO product);
}