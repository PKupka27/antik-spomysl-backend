package cz.antik.newsletter.model.pofil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLOrderItemDTO {

    private Integer pofilId;
    private Integer ident;
    private String title;
    private Double price;
    private String imageFrontUrl;
    private Integer quantity;
}
