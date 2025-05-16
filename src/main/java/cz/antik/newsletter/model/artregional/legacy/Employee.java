package cz.antik.newsletter.model.artregional.legacy;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Employee {
    private String description;
    private Long id_product;
    private Long id_feature;
    private String value;
    private String description_short;
}