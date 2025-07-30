package cz.antik.newsletter.model.antik;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ConfigurationDTO {
    private String id;
    private String key;
    private String value;
}