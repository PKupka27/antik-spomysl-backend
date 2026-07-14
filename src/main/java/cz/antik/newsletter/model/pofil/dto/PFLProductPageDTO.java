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
public class PFLProductPageDTO {

    private List<PFLProductDTO> items;
    private long total;
    private int page;
    private int pageSize;
    private int totalPages;
}
