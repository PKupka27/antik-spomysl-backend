package cz.antik.newsletter.model.artregional;

import java.util.List;

import lombok.Data;

@Data
public class ARProductFilterInput {
    private String search;
    private List<String> authorIds;
    private List<String> categoryIds;
    private List<String> subcategoryIds;
    private List<String> techniqueIds;
    private Integer page = 0;
    private Integer size = 12;
}