package cz.antik.newsletter.model.vykup.dao;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseSeller {

    private String name;
    private String address;
    private String idDocumentNumber;
    /** Volitelné. */
    private LocalDate birthDate;
    /** Volitelné. */
    private String ico;
    /** Volitelné. */
    private String dic;
}
