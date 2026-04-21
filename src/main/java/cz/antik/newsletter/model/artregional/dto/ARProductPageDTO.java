package cz.antik.newsletter.model.artregional.dto;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.ARProductDTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@AllArgsConstructor
@Builder
public class ARProductPageDTO {
    private List<ARProductDTO> products;
    private int totalPages;
    private int currentPage;
    private long totalElements;
}