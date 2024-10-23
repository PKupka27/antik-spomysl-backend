package cz.antik.newsletter.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChangeReservationRequest {

    private Reservation reservation;

    private boolean sendConfirmationEmail;
}