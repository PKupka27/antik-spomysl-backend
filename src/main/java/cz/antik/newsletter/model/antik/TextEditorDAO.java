package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TextEditorDAO {

    @Id
    private String id;

    private String key;

    private String content;

}