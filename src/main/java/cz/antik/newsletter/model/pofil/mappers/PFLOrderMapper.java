package cz.antik.newsletter.model.pofil.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;

@Mapper(componentModel = "spring")
public interface PFLOrderMapper {

    PFLOrderDTO toDTO(PFLOrderDAO dao);

    PFLOrderDAO toDAO(PFLOrderDTO dto);

    PFLOrderItemDTO toItemDTO(PFLOrderItemDAO dao);

    PFLOrderItemDAO toItemDAO(PFLOrderItemDTO dto);
}
