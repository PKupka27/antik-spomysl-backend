package cz.antik.newsletter.model.artregional.dao;


import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Document(collection = "arauthors")
public class ARAuthorDAO {

    // name, signature
}
