package cz.antik.newsletter.model;

public class ChangeReservationRequest {

    private Reservation reservation;

    private boolean sendConfirmationEmail;

    public ChangeReservationRequest(Reservation reservation, boolean sendConfirmationEmail) {
        this.reservation = reservation;
        this.sendConfirmationEmail = sendConfirmationEmail;
    }

    public ChangeReservationRequest() {
    }

    public Reservation getReservation() {
        return reservation;
    }

    public void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public boolean isSendConfirmationEmail() {
        return sendConfirmationEmail;
    }

    public void setSendConfirmationEmail(boolean sendConfirmationEmail) {
        this.sendConfirmationEmail = sendConfirmationEmail;
    }
}
