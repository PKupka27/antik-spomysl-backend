package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PFLExchangeRateServiceTest {

    @Mock ConfigurationService configurationService;

    PFLExchangeRateService service;
    MutableClock clock;

    /** Clock s ručně posouvaným časem (pro TTL cache). */
    static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-16T10:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        service = new PFLExchangeRateService(configurationService, clock);
    }

    private void stubCzk(String value) {
        when(configurationService.findByKey("EUR_CZK"))
            .thenReturn(value == null ? null : new ConfigurationDTO("x", "EUR_CZK", value));
    }

    @Test
    void validDotValue() {
        stubCzk("24.35");
        PFLExchangeRateService.Rates r = service.current();
        assertThat(r.eurCzk()).isEqualTo(24.35);
        assertThat(r.eurCzkDefault()).isFalse();
    }

    @Test
    void decimalCommaAccepted() {
        stubCzk("24,35");
        assertThat(service.current().eurCzk()).isEqualTo(24.35);
        assertThat(service.current().eurCzkDefault()).isFalse();
    }

    @Test
    void missingFallsBackToDefault() {
        stubCzk(null);
        PFLExchangeRateService.Rates r = service.current();
        assertThat(r.eurCzk()).isEqualTo(27.0);
        assertThat(r.eurCzkDefault()).isTrue();
        assertThat(r.eurUsd()).isEqualTo(1.30);
        assertThat(r.eurUsdDefault()).isTrue();
    }

    @Test
    void nonNumericFallsBackToDefault() {
        stubCzk("abc");
        PFLExchangeRateService.Rates r = service.current();
        assertThat(r.eurCzk()).isEqualTo(27.0);
        assertThat(r.eurCzkDefault()).isTrue();
    }

    @Test
    void outOfRangeFallsBackToDefault() {
        stubCzk("240");
        PFLExchangeRateService.Rates r = service.current();
        assertThat(r.eurCzk()).isEqualTo(27.0);
        assertThat(r.eurCzkDefault()).isTrue();
    }

    @Test
    void eurCzkShortcut() {
        stubCzk("25.1");
        assertThat(service.eurCzk()).isEqualTo(25.1);
    }

    @Test
    void save_storesCzkThenUsd_withNullId() {
        service.save(24.5, 1.08);

        ArgumentCaptor<ConfigurationDTO> captor = ArgumentCaptor.forClass(ConfigurationDTO.class);
        verify(configurationService, times(2)).saveConfiguration(captor.capture());
        List<ConfigurationDTO> saved = captor.getAllValues();
        assertThat(saved)
            .extracting(ConfigurationDTO::getId, ConfigurationDTO::getKey, ConfigurationDTO::getValue)
            .containsExactly(tuple(null, "EUR_CZK", "24.5"), tuple(null, "EUR_USD", "1.08"));
    }

    @Test
    void save_outOfRangeCzk_throwsAndSavesNothing() {
        assertThatThrownBy(() -> service.save(5.0, 1.08))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("15–40");
        verify(configurationService, never()).saveConfiguration(any());
    }

    @Test
    void save_outOfRangeUsd_throwsAndSavesNothing() {
        assertThatThrownBy(() -> service.save(24.5, 3.0))
            .isInstanceOf(IllegalArgumentException.class);
        verify(configurationService, never()).saveConfiguration(any());
    }

    // ─── cache (TTL 60 s) ────────────────────────────────────────────────────

    @Test
    void cache_secondCallWithinTtl_doesNotReadAgain() {
        stubCzk("25");
        assertThat(service.eurCzk()).isEqualTo(25.0);
        clock.advance(Duration.ofSeconds(59));
        assertThat(service.eurCzk()).isEqualTo(25.0);
        verify(configurationService, times(1)).findByKey("EUR_CZK");
    }

    @Test
    void cache_afterTtl_readsAgain() {
        stubCzk("25");
        service.current();
        clock.advance(Duration.ofSeconds(60));
        service.current();
        verify(configurationService, times(2)).findByKey("EUR_CZK");
    }

    @Test
    void cache_afterSave_readsAgain() {
        stubCzk("25");
        service.current();
        service.save(26.0, null);
        verify(configurationService, times(2)).findByKey("EUR_CZK");
    }

    @Test
    void cache_afterInvalidate_readsAgain() {
        stubCzk("25");
        service.current();
        service.invalidate();
        service.current();
        verify(configurationService, times(2)).findByKey("EUR_CZK");
    }
}
