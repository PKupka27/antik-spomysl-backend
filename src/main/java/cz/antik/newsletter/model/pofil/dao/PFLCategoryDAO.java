package cz.antik.newsletter.model.pofil.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "pflCategories")
public class PFLCategoryDAO {

    @Id
    private Integer id;

    private String nameCs;
    private String nameEn;
    private String nameDe;
    private String nameFr;

    private String slug;
    private Integer level;
    private Integer parentId;
    private Integer itemCount;
}
