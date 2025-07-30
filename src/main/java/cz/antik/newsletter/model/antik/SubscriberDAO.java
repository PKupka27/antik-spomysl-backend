package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriberDAO {

    @Id
    private String id;

    private String email;

    private List<String> subscribedCategories;

}