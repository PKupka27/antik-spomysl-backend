package cz.antik.newsletter.model;

import cz.antik.newsletter.model.antik.Product;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Question {
    String name;
    String email;
    String phone;
    String message;

    Product product;
}