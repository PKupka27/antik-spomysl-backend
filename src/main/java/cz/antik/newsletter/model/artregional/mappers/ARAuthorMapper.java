package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import cz.antik.newsletter.model.artregional.dao.ARAuthorDAO;
import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;

@Mapper(componentModel = "spring")
public interface ARAuthorMapper {

    // This instance can be used if you're not using Spring to inject the mapper
    ARAuthorMapper INSTANCE = Mappers.getMapper(ARAuthorMapper.class);

    // Mapping methods
    ARAuthorDTO toDTO(ARAuthorDAO arAuthorDAO);
    ARAuthorDAO toDAO(ARAuthorDTO arAuthorDTO);
}
