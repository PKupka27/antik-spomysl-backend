package cz.antik.newsletter.service.antik;

import java.util.List;

import cz.antik.newsletter.model.ProductPieceAction;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationAction;
import cz.antik.newsletter.model.antik.ReservationStatus;

public interface ReservationService {

    List<Reservation> getAllReservations(List<ReservationStatus> isArchive);

    Reservation saveReservation(Reservation reservation);

    Reservation changeReservationStatus(Reservation reservation, ReservationAction action, boolean sendConfirmationEmail);
    void checkExpirationComingReservations();

    Reservation createNewReservation(Reservation reservation, boolean sendConfirmationEmail);
    Reservation addProducts(String id, List<Product> products);

    Reservation generateDocument(String id);

    public void deleteOldReservations();

    Reservation approveReservationSection(String id, String productPlacement, Reservation reservation);
    Reservation editProdictPieceAmount(String id, String productId, ProductPieceAction action);
}