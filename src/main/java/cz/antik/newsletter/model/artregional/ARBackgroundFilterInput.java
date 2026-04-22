package cz.antik.newsletter.model.artregional;

import java.util.List;

import lombok.Data;

@Data
public class ARBackgroundFilterInput {
    private String q;

    private List<String> sortFields;
    private List<String> sortDirections;
}
