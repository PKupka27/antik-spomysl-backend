package cz.antik.newsletter.model.pofil.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLArchivedProductDTO;

@Mapper(componentModel = "spring")
public interface PFLArchivedProductMapper {

    @Mapping(target = "categoryName", ignore = true)
    @Mapping(target = "insertedAt", expression = "java(dao.getInsertedAt() != null ? String.valueOf(dao.getInsertedAt()) : null)")
    @Mapping(target = "soldAt", expression = "java(dao.getSoldAt() != null ? String.valueOf(dao.getSoldAt()) : null)")
    PFLArchivedProductDTO toDTO(PFLArchivedProductDAO dao);
}
