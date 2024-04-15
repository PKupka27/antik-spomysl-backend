package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.service.ReservationRepository;

@RestController
@RequestMapping("/reservations")
public class ReservationController extends BaseController {

    private final ReservationRepository reservationService;

    @Autowired
    public ReservationController(ReservationRepository reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping
    public List<Reservation> getAllReservations() {
        return reservationService.getAllReservations();
    }

    @PostMapping("/confirm")
    public Reservation confirmReservation(@RequestBody  Reservation reservation) {
        return reservationService.confirmReservation(reservation);
    }

    @DeleteMapping("/{id}")
    public void cancelReservation(@PathVariable String id) {
        reservationService.cancelReservation(id);
    }
}
