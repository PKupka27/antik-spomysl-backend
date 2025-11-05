package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class ReservationDAO {

    @Id
    private String id;

    String name;

    String surname;
    String email;
    String phone;
    String message;

    @DBRef
    List<ProductDAO> products;

    private Boolean paid;

    private ReservationStatus status;

    @CreatedDate
    @Field("dateCreated")
    private Instant dateCreated;

    @LastModifiedDate
    private Instant lastUpdated;

    @Field("dateConfirmed")
    private Instant dateConfirmed;
    private Instant endOfReservation;

    private String note;
    private String customerNote;

    private Double transportPrice;

    private String generatedDocUrl;

    private boolean approvedByOldStore;
    private boolean approvedByNewStore;
    private boolean approvedByRental;
}