package cz.antik.newsletter.service.vykup;

import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.List;

import cz.antik.newsletter.configuration.AppVykupProperties;
import cz.antik.newsletter.model.vykup.dao.VykupCounterDAO;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Atomická počítadla výkupů v kolekci vykupCounters (oddělená od pflCounters).
 * Stejný princip jako PFLOrderServiceImpl.nextOrderSeq: findAndModify + pipeline
 * {@code seq = ($seq ?? init) + 1}, returnNew + upsert.
 */
@Service
public class VykupCounterService {

    static final String DOC_COUNTER_PREFIX = "vykupDoc-";
    static final String ITEM_COUNTER = "vykupItem";

    private final MongoTemplate mongoTemplate;
    private final Clock clock;
    private final AppVykupProperties props;

    public VykupCounterService(MongoTemplate mongoTemplate, Clock clock, AppVykupProperties props) {
        this.mongoTemplate = mongoTemplate;
        this.clock = clock;
        this.props = props;
    }

    public record DocumentNumber(int year, String number) {}

    /** Rok podle Europe/Prague (Clock bean); pořadí se resetuje každý leden. Čísla se nikdy nevrací. */
    public DocumentNumber nextDocumentNumber() {
        int year = ZonedDateTime.now(clock).getYear();
        long seq = next(DOC_COUNTER_PREFIX + year, 0L);
        return new DocumentNumber(year, VykupNumbers.documentNumber(year, seq));
    }

    /** Globální ID položky; první volání inicializuje na app.vykup.item-id-start, pak +1. */
    public int nextItemId() {
        if (props.itemIdStart() < 0) {
            throw new IllegalStateException("app.vykup.item-id-start musí být ≥ 0");
        }
        long id = next(ITEM_COUNTER, props.itemIdStart());
        VykupNumbers.itemCode(id); // kontrola limitu 99999
        return (int) id;
    }

    private long next(String counterId, long initValue) {
        VykupCounterDAO counter = mongoTemplate.findAndModify(
            query(where("_id").is(counterId)),
            // $setOnInsert + $inc na stejném poli MongoDB odmítá → pipeline update
            AggregationUpdate.from(List.<AggregationOperation>of(ctx -> new Document("$set",
                new Document("seq", new Document("$add", List.of(
                    new Document("$ifNull", List.of("$seq", initValue)), 1L)))))),
            FindAndModifyOptions.options().returnNew(true).upsert(true),
            VykupCounterDAO.class);
        if (counter == null || counter.getSeq() == null) {
            throw new IllegalStateException("Nepodařilo se vygenerovat pořadí: " + counterId);
        }
        return counter.getSeq();
    }
}
