package cz.antik.newsletter.model.pofil.dao;

import jakarta.validation.Valid;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Shipping configuration document.
 * Single document with _id = "default" in collection {@code pflShippingConfig}.
 * Seeded on first startup by {@link cz.antik.newsletter.runner.pofil.PFLShippingConfigRunner}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "pflShippingConfig")
public class PFLShippingConfigDAO {

    @Id
    private String id; // always "default"

    @Valid
    private List<PFLShippingCountryEntry> countries;

    private Long updatedAt;
    private String updatedBy;
}
