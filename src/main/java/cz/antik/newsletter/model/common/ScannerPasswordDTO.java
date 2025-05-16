package cz.antik.newsletter.model.common;
import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScannerPasswordDTO {

    private String id;
    private String password;
    private Instant dateCreated;
}