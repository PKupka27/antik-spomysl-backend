package cz.antik.newsletter.model.antik;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriberDTO {

    private String id;

    private String email;

    private List<String> subscribedCategories;

}