package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.artregional.dao.AROrderDAO;
import cz.antik.newsletter.model.artregional.dto.AROrderDTO;

@Mapper(componentModel = "spring")
public interface AROrderMapper {

    AROrderDTO toDTO(AROrderDAO arOrderDAO);
    AROrderDAO toDAO(AROrderDTO arOrderDTO);
}