package cz.antik.newsletter.model.pofil.dao;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLEmailLogEntry {
    private String templateKey;
    private String to;
    private Long sentAt;
    private boolean success;
    private String error;
}
