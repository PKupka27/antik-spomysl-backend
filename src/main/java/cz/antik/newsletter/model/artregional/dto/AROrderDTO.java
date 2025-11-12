package cz.antik.newsletter.model.artregional.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AROrderDTO {

    private String id;

    private String name;

    private String email;

    private String address;

    private String shipping;

    private String payment;

    private List<ARProductDTO> products = new ArrayList<>();
}