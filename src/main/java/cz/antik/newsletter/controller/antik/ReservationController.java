package cz.antik.newsletter.controller.antik;

import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.ProductPieceAction;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationAction;
import cz.antik.newsletter.model.antik.ReservationStatus;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.payload.request.ChangeReservationRequest;
import cz.antik.newsletter.service.antik.ReservationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/reservations")
@RequiredArgsConstructor
public class ReservationController extends BaseController {

    private final ReservationService reservationService;

    @PostMapping("/filter")
    public List<Reservation> getAllReservations(@RequestBody List<ReservationStatus> statuses) {
        return reservationService.getAllReservations(statuses);
    }

    @PutMapping("/{action}")
    public Reservation changeReservationStatus(@RequestBody ChangeReservationRequest reservationRequest, @PathVariable ReservationAction action) {
        return reservationService.changeReservationStatus(reservationRequest.getReservation(), action, reservationRequest.isSendConfirmationEmail());
    }

    @PostMapping
    public Reservation createReservation(@RequestBody ChangeReservationRequest reservationRequest) {
        return reservationService.createNewReservation(reservationRequest.getReservation(), reservationRequest.isSendConfirmationEmail());
    }

    @PatchMapping("/{id}/products")
    public Reservation addProducts(@PathVariable String id, @RequestBody List<Product> products) {
        return reservationService.addProducts(id, products);
    }

    @PostMapping("/{id}/generate")
    public Reservation generateProductList(@PathVariable String id) {
        return reservationService.generateDocument(id);
    }

    @PatchMapping("/{id}/approve/{productPlacement}")
    public Reservation approveReservationSection(@PathVariable String id, @PathVariable String productPlacement, @RequestBody Reservation reservation) {
        return reservationService.approveReservationSection(id, productPlacement, reservation);
    }

    @PatchMapping("/{id}/product/{productId}/edit/{action}")
    public Reservation approveReservationSection(@PathVariable String id, @PathVariable String productId, @PathVariable ProductPieceAction action) {
        return reservationService.editProdictPieceAmount(id, productId, action);
    }
}