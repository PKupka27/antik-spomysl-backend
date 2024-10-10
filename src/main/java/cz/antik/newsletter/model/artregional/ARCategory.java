package cz.antik.newsletter.model.artregional;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.Category;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "arcategories")
public class ARCategory {

    @Id
    private String id;
    private String title;

    @DBRef
    private Category parentCategory;

    @DBRef
    private List<ARCategory> subcategories = new ArrayList<>();
}
