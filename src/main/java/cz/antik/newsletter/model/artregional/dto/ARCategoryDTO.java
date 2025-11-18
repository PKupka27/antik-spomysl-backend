package cz.antik.newsletter.model.artregional.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ARCategoryDTO {

    private String id;
    private String title;

    private String parentId;

    private List<ARCategoryDTO> subcategories = new ArrayList<>();

}