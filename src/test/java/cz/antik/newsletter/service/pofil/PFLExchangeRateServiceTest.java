package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @InjectMocks PFLExchangeRateService service;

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
}
