package cz.antik.newsletter.model.artregional.dto;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;

import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.model.artregional.dao.ARCategoryDAO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ARCategoryDTO {

    private String id;
    private String title;

    private Category parentCategory;

    private List<ARCategoryDAO> subcategories = new ArrayList<>();
}
