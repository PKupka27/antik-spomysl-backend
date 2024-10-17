package cz.antik.newsletter.model;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DiscountProductsRequest {

    private List<Product> products;

    private Float discount;
}
