package cz.antik.newsletter.model.pofil.dao;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLStatusHistoryEntry {
    private String status;
    private Long at;
    private String by;   // reserved for future admin user tracking
    private String note;
}
