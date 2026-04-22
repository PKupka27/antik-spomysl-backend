package cz.antik.newsletter.model.artregional;

import java.util.List;

import lombok.Data;

@Data
public class ARMotiveFilterInput {
    private String q;

    private List<String> sortFields;
    private List<String> sortDirections;
}
