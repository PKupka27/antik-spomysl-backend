package cz.antik.newsletter.model.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Dimension {

    private Long height;

    private Long width;

    private Long depth;
}