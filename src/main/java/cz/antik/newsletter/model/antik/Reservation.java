package cz.antik.newsletter.model.antik;

import java.time.Instant;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class Reservation {

    String id;
    String name;
    String surname;
    String email;
    String phone;
    String message;

    List<Product> products;

    List<Product> unavailableProducts;

    private Boolean paid;

    private ReservationStatus status;

    private Instant dateCreated;
    private Instant dateConfirmed;
    private Instant dateOfLending;

    private Instant lastUpdated;

    private Instant endOfReservation;

    private String note;
    private String customerNote;

    private Double transportPrice;

    private String generatedDocUrl;

    private boolean approvedByOldStore;
    private boolean approvedByNewStore;
    private boolean approvedByRental;
}