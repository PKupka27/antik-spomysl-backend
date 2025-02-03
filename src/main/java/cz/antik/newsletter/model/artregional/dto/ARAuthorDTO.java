package cz.antik.newsletter.model.artregional.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ARAuthorDTO {

    private String id;

    private String name;

    private String surname;

    private String description;

    private Integer yearOfBirth;
    private Integer yearOfDeath;
}