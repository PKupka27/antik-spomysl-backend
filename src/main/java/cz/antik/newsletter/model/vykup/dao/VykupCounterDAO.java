package cz.antik.newsletter.model.vykup.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Atomická počítadla výkupů ("vykupDoc-{rok}", "vykupItem"); stejný tvar jako pflCounters. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "vykupCounters")
public class VykupCounterDAO {

    @Id
    private String id;

    private Long seq;
}
