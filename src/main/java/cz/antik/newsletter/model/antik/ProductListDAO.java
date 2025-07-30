package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Document(collection = "productlists")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductListDAO {

    @Id
    private String id;

    private String name;

    @DBRef
    private List<ProductDAO> products = new ArrayList<>();

    private String generatedDocUrl;
}