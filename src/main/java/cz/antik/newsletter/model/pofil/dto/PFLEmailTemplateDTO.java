package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLEmailTemplateDTO {

    private String id;
    private String key;
    private String label;
    private String subject;
    private String body;
    private List<String> variables;
    private String type;
    private boolean active;
    private Long createdAt;
    private Long updatedAt;
}
