package cz.antik.newsletter.model.artregional.dao;


import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Document(collection = "arauthors")
public class ARAuthorDAO {

    @Id
    private String id;

    private String name;

    private String surname;

    private String description;

    private Integer yearOfBirth;
    private Integer yearOfDeath;

}