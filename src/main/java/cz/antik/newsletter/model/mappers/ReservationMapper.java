package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationDAO;

@Mapper(componentModel = "spring")
public interface ReservationMapper {
    Reservation toDTO(ReservationDAO dao);
    ReservationDAO toDAO(Reservation dto);
}