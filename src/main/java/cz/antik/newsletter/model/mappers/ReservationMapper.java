package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationDAO;

@Mapper(componentModel = "spring", uses = ImageAltMapper.class)
public interface ReservationMapper {
    Reservation toDTO(ReservationDAO dao);
    ReservationDAO toDAO(Reservation dto);

    @Mapping(target = "id", ignore = true) // Don't overwrite the DB ID
    void updateDAOFromDTO(Reservation dto, @MappingTarget ReservationDAO dao);

    @Mapping(target = "id", ignore = true)
    ReservationDAO duplicate(ReservationDAO source);
}