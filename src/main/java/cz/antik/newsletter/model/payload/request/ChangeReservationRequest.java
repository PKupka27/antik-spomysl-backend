package cz.antik.newsletter.model.payload.request;

import cz.antik.newsletter.model.antik.Reservation;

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