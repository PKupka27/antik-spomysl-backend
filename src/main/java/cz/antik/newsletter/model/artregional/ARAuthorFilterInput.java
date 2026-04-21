package cz.antik.newsletter.model.artregional;

import java.util.List;

import lombok.Data;

@Data
public class ARAuthorFilterInput {
    private String q;
    
    // paging and sorting
    private Integer page;
    private Integer size;
    private List<String> sortFields;
    private List<String> sortDirections;
}