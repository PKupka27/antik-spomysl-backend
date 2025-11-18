package cz.antik.newsletter.model.antik;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductListDTO {

    private String id;

    private String name;

    private List<Product> products = new ArrayList<>();

    private String password;

    private String generatedDocUrl;
}