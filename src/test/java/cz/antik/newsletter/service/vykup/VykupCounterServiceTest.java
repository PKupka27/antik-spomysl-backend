package cz.antik.newsletter.service.vykup;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import cz.antik.newsletter.configuration.AppVykupProperties;
import cz.antik.newsletter.model.vykup.dao.VykupCounterDAO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VykupCounterServiceTest {

    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");
    /** 31. 12. 2026 23:30 UTC = 1. 1. 2027 00:30 v Praze. */
    private static final Clock NEW_YEAR_IN_PRAGUE = Clock.fixed(Instant.parse("2026-12-31T23:30:00Z"), PRAGUE);

    private final MongoTemplate mongo = mock(MongoTemplate.class);

    private VykupCounterService service(Clock clock, long itemIdStart) {
        return new VykupCounterService(mongo, clock,
            new AppVykupProperties("antik-vykup-archiv", "eu-central-1", 5, itemIdStart, 5_000_000));
    }

    private void counterReturns(long seq) {
        when(mongo.findAndModify(any(Query.class), any(UpdateDefinition.class), any(FindAndModifyOptions.class),
            eq(VykupCounterDAO.class))).thenReturn(new VykupCounterDAO("x", seq));
    }

    @Test
    void documentNumberUsesPragueYearAcrossNewYear() {
        counterReturns(1);
        VykupCounterService.DocumentNumber num = service(NEW_YEAR_IN_PRAGUE, 0).nextDocumentNumber();

        assertThat(num.year()).isEqualTo(2027);
        assertThat(num.number()).isEqualTo("P27001");
        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        verify(mongo).findAndModify(q.capture(), any(UpdateDefinition.class), any(FindAndModifyOptions.class),
            eq(VykupCounterDAO.class));
        assertThat(q.getValue().getQueryObject().get("_id")).isEqualTo("vykupDoc-2027");
    }

    @Test
    void lastDayOfYearInPragueStaysInOldYear() {
        counterReturns(15);
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T22:30:00Z"), PRAGUE); // 23:30 v Praze
        assertThat(service(clock, 0).nextDocumentNumber().number()).isEqualTo("P26015");
    }

    @Test
    void documentSeqOverflow() {
        counterReturns(1000);
        assertThatThrownBy(() -> service(NEW_YEAR_IN_PRAGUE, 0).nextDocumentNumber())
            .isInstanceOf(VykupValidationException.class)
            .hasMessageContaining("2027");
    }

    @Test
    void itemIdCounterIsGlobalAndInitialisedFromItemIdStart() {
        counterReturns(66574);
        int id = service(NEW_YEAR_IN_PRAGUE, 66573).nextItemId();

        assertThat(id).isEqualTo(66574);
        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> u = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongo).findAndModify(q.capture(), u.capture(), any(FindAndModifyOptions.class), eq(VykupCounterDAO.class));
        assertThat(q.getValue().getQueryObject().get("_id")).isEqualTo("vykupItem");
        // seq = ($seq ?? itemIdStart) + 1
        Document stage = ((AggregationUpdate) u.getValue()).toPipeline(Aggregation.DEFAULT_CONTEXT).get(0);
        assertThat(stage.toJson()).contains("\"$ifNull\": [\"$seq\", 66573]").contains("\"$add\"");
    }

    @Test
    void itemIdOverflow() {
        counterReturns(100_000);
        assertThatThrownBy(() -> service(NEW_YEAR_IN_PRAGUE, 0).nextItemId())
            .isInstanceOf(VykupValidationException.class);
    }
}
