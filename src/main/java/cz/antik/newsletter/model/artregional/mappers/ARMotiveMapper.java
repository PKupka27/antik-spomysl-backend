package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;
import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;

@Mapper(componentModel = "spring")
public interface ARMotiveMapper {

    ARMotiveDTO toDTO(ARMotiveDAO arMotiveDAO);
    ARMotiveDAO toDAO(ARMotiveDTO arMotiveDTO);
}
