package cz.antik.newsletter.model.vykup.dao;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseSignature {

    private SignatureType type;
    private String s3Key;
    private Instant signedAt;
    /** Admin, který podpis pořídil. */
    private String signedBy;
}
