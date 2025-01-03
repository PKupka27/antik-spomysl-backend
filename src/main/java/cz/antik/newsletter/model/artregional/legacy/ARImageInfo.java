package cz.antik.newsletter.model.artregional.legacy;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "arimageinfos")
public class ARImageInfo {
    private Integer id;
    private String url;
    private String watermarkUrl;
    private Integer productId;
    private Boolean main;
}