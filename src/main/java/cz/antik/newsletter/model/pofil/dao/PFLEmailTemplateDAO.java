package cz.antik.newsletter.model.pofil.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "pflEmailTemplates")
public class PFLEmailTemplateDAO {

    @Id
    private String id;

    @Indexed(unique = true)
    private String key;

    private String label;
    private String subject;
    private String body;
    private List<String> variables;
    private String type; // DEFAULT | MANUAL
    private boolean active;
    private Long createdAt;
    private Long updatedAt;
}
