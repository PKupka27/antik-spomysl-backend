package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.antik.CustomerDAO;
import cz.antik.newsletter.model.antik.CustomerDTO;

@Mapper(componentModel = "spring")
public interface CustomerMapper {
    CustomerDTO toDTO(CustomerDAO dao);
    CustomerDAO toDAO(CustomerDTO dto);
}