package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ConfigurationDAO {
    @Id
    private String id;
    private String key;
    private String value;
}