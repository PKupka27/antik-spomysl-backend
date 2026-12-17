package cz.antik.newsletter.runner.pofil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PFLExchangeRateRunnerTest {

    @Mock ConfigurationService configurationService;
    @Mock PFLExchangeRateService exchangeRateService;

    @InjectMocks PFLExchangeRateRunner runner;

    @Test
    void missingKey_saves27_andInvalidatesCache() {
        when(configurationService.findByKey("EUR_CZK")).thenReturn(null);
        when(configurationService.findByKey("EUR_CZK_CUSTOMER")).thenReturn(new ConfigurationDTO("y", "EUR_CZK_CUSTOMER", "23"));

        runner.run(null);

        ArgumentCaptor<ConfigurationDTO> cap = ArgumentCaptor.forClass(ConfigurationDTO.class);
        verify(configurationService).saveConfiguration(cap.capture());
        assertThat(cap.getValue().getId()).isNull();
        assertThat(cap.getValue().getKey()).isEqualTo("EUR_CZK");
        assertThat(cap.getValue().getValue()).isEqualTo("27");
        verify(exchangeRateService).invalidate();
    }

    @Test
    void missingCustomerKey_saves24_internalUntouched() {
        when(configurationService.findByKey("EUR_CZK")).thenReturn(new ConfigurationDTO("x", "EUR_CZK", "26"));
        when(configurationService.findByKey("EUR_CZK_CUSTOMER")).thenReturn(null);

        runner.run(null);

        ArgumentCaptor<ConfigurationDTO> cap = ArgumentCaptor.forClass(ConfigurationDTO.class);
        verify(configurationService).saveConfiguration(cap.capture());
        assertThat(cap.getValue().getId()).isNull();
        assertThat(cap.getValue().getKey()).isEqualTo("EUR_CZK_CUSTOMER");
        assertThat(cap.getValue().getValue()).isEqualTo("24");
        verify(exchangeRateService).invalidate();
    }

    @Test
    void bothMissing_savesBoth() {
        when(configurationService.findByKey("EUR_CZK")).thenReturn(null);
        when(configurationService.findByKey("EUR_CZK_CUSTOMER")).thenReturn(null);

        runner.run(null);

        ArgumentCaptor<ConfigurationDTO> cap = ArgumentCaptor.forClass(ConfigurationDTO.class);
        verify(configurationService, times(2)).saveConfiguration(cap.capture());
        assertThat(cap.getAllValues()).extracting(ConfigurationDTO::getKey, ConfigurationDTO::getValue)
            .containsExactly(tuple("EUR_CZK", "27"), tuple("EUR_CZK_CUSTOMER", "24"));
        verify(exchangeRateService).invalidate();
    }

    @Test
    void existingKeys_areNeverOverwritten() {
        when(configurationService.findByKey("EUR_CZK")).thenReturn(new ConfigurationDTO("x", "EUR_CZK", "26"));
        when(configurationService.findByKey("EUR_CZK_CUSTOMER")).thenReturn(new ConfigurationDTO("y", "EUR_CZK_CUSTOMER", "23.5"));

        runner.run(null);

        verify(configurationService, never()).saveConfiguration(any());
        verify(exchangeRateService, never()).invalidate();
    }
}
