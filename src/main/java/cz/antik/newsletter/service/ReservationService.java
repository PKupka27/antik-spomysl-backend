package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.ReservationAction;
import cz.antik.newsletter.model.ReservationStatus;

public interface ReservationService {

    List<Reservation> getAllReservations(List<ReservationStatus> isArchive);

    Reservation saveReservation(Reservation reservation);

    Reservation changeReservationStatus(Reservation reservation, ReservationAction action, boolean sendConfirmationEmail);
    void checkExpirationComingReservations();

    Reservation createNewReservation(Reservation reservation, boolean sendConfirmationEmail);
    Reservation addProducts(String id, List<Product> products);

    Reservation generateDocument(String id);
}