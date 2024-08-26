package cz.antik.newsletter.model;

import java.time.Instant;
import java.util.List;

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

    private Instant lastUpdated;

    private Instant endOfReservation;

    private String note;
    private String customerNote;

    public Reservation() {
    }

    public Reservation(String id, String name, String surname, String email, String phone, String message, List<Product> products,
                       List<Product> unavailableProducts, Boolean paid, ReservationStatus status, Instant dateCreated, Instant dateConfirmed,
                       Instant lastUpdated,
                       Instant endOfReservation, String note, String customerNote) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.phone = phone;
        this.message = message;
        this.products = products;
        this.unavailableProducts = unavailableProducts;
        this.paid = paid;
        this.status = status;
        this.dateCreated = dateCreated;
        this.dateConfirmed = dateConfirmed;
        this.lastUpdated = lastUpdated;
        this.endOfReservation = endOfReservation;
        this.note = note;
        this.customerNote = customerNote;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<Product> getProducts() {
        return products;
    }

    public void setProducts(List<Product> products) {
        this.products = products;
    }

    public String getSurname() {
        return surname;
    }

    public void setSurname(String surname) {
        this.surname = surname;
    }

    public Boolean getPaid() {
        return paid;
    }

    public void setPaid(Boolean paid) {
        this.paid = paid;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public void setStatus(ReservationStatus status) {
        this.status = status;
    }

    public Instant getDateCreated() {
        return dateCreated;
    }

    public void setDateCreated(Instant dateCreated) {
        this.dateCreated = dateCreated;
    }

    public Instant getDateConfirmed() {
        return dateConfirmed;
    }

    public void setDateConfirmed(Instant dateConfirmed) {
        this.dateConfirmed = dateConfirmed;
    }

    public Instant getEndOfReservation() {
        return endOfReservation;
    }

    public void setEndOfReservation(Instant endOfReservation) {
        this.endOfReservation = endOfReservation;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public List<Product> getUnavailableProducts() {
        return unavailableProducts;
    }

    public void setUnavailableProducts(List<Product> unavailableProducts) {
        this.unavailableProducts = unavailableProducts;
    }

    public String getCustomerNote() {
        return customerNote;
    }

    public void setCustomerNote(String customerNote) {
        this.customerNote = customerNote;
    }

    public Instant getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(Instant lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}
