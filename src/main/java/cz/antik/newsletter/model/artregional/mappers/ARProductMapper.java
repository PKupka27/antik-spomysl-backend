package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import cz.antik.newsletter.model.artregional.dao.ARProductDAO;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;

@Mapper(componentModel = "spring", uses = {ARCategoryMapper.class, ARMotiveMapper.class, ARAuthorMapper.class})
public interface ARProductMapper {

    ARProductMapper INSTANCE = Mappers.getMapper(ARProductMapper.class);

    ARProductDTO toDTO(ARProductDAO arProductDAO);

    ARProductDAO toDAO(ARProductDTO arProductDTO);
}
