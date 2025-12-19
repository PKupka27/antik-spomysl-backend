package cz.antik.newsletter.model.artregional.dto;

import java.util.List;

import cz.antik.newsletter.model.artregional.dao.ARProductDAO;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ARProductPageDTO {
    private List<ARProductDAO> products;
    private int totalPages;
    private int currentPage;
}