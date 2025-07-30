package cz.antik.newsletter.model.antik;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TextEditor {

    private String id;

    private String key;

    private String content;
}