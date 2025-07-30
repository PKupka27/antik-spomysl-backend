package cz.antik.newsletter.model.payload.request;

import java.util.List;

import cz.antik.newsletter.model.antik.Product;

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