package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.ReservationDAO;
import cz.antik.newsletter.repository.ReservationRepository;

@Service
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;

    private ModelMapper modelMapper;

    @Autowired
    public ReservationServiceImpl(ReservationRepository reservationRepository, ModelMapper modelMapper) {
        this.reservationRepository = reservationRepository;
        this.modelMapper = modelMapper;
    }

    @Override
    public List<Reservation> getAllReservations() {
        return reservationRepository.findAll().stream().map(reservationDAO -> convertEntityToDTO(reservationDAO)).collect(Collectors.toList());
    }

    @Override
    public Reservation saveReservation(Reservation reservation) {
        ReservationDAO reservationDao = reservationRepository.save(convertDTOtoEntity(reservation));
        return convertEntityToDTO(reservationDao);
    }

    private Reservation convertEntityToDTO(ReservationDAO reservationDAO) {
        Reservation dto = modelMapper.map(reservationDAO, Reservation.class);
        return dto;
    }

    private ReservationDAO convertDTOtoEntity(Reservation reservation) {
        ReservationDAO dao = modelMapper.map(reservation, ReservationDAO.class);
        return dao;
    }
}
