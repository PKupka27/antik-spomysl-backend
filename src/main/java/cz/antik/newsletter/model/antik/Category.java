package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Category {
    @Id
    private String id;
    private String parentId;
    private String title;
    private String titleEn;
    private String titleDe;
    private String titleFr;
    private String className;
    /** Pořadí kořenové kategorie (1…n). U podkategorií se nepoužívá – ty se řadí podle českého title. */
    private Integer order;
    private String iconUrl;
    private String iconHoverUrl;

    @DBRef
    private List<Category> subcategories = new ArrayList<>();

}