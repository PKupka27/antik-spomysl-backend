package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PFLExchangeRateControllerTest {

    @Mock ConfigurationService configurationService;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        PFLExchangeRateController controller =
            new PFLExchangeRateController(new PFLExchangeRateService(configurationService, java.time.Clock.systemUTC()));
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new PFLRestControllerAdvice()).build();
    }

    @Test
    void get_missingRate_returnsDefaultWithFlag() throws Exception {
        mvc.perform(get("/pofil/exchange-rates"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eurCzk").value(27.0))
            .andExpect(jsonPath("$.eurCzkDefault").value(true))
            .andExpect(jsonPath("$.eurUsd").value(1.30))
            .andExpect(jsonPath("$.eurUsdDefault").value(true))
            .andExpect(jsonPath("$.eurCzkCustomer").value(24.0))
            .andExpect(jsonPath("$.eurCzkCustomerDefault").value(true));
    }

    @Test
    void get_storedRate_returnsItWithoutFlag() throws Exception {
        when(configurationService.findByKey("EUR_CZK")).thenReturn(new ConfigurationDTO("1", "EUR_CZK", "24.35"));
        when(configurationService.findByKey("EUR_USD")).thenReturn(new ConfigurationDTO("2", "EUR_USD", "1.08"));
        when(configurationService.findByKey("EUR_CZK_CUSTOMER")).thenReturn(new ConfigurationDTO("3", "EUR_CZK_CUSTOMER", "23.5"));
        mvc.perform(get("/pofil/exchange-rates"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eurCzk").value(24.35))
            .andExpect(jsonPath("$.eurCzkDefault").value(false))
            .andExpect(jsonPath("$.eurUsd").value(1.08))
            .andExpect(jsonPath("$.eurUsdDefault").value(false))
            .andExpect(jsonPath("$.eurCzkCustomer").value(23.5))
            .andExpect(jsonPath("$.eurCzkCustomerDefault").value(false));
    }

    @Test
    void put_outOfRange_returns400() throws Exception {
        mvc.perform(put("/pofil/exchange-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"eurCzk\":99,\"eurUsd\":1.08}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Kurz EUR→CZK musí být v rozmezí 15–40"));
        verify(configurationService, never()).saveConfiguration(any());
    }

    @Test
    void put_eurCzkCustomer_isSaved() throws Exception {
        mvc.perform(put("/pofil/exchange-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"eurCzkCustomer\":24.5}"))
            .andExpect(status().isOk());
        verify(configurationService).saveConfiguration(
            org.mockito.ArgumentMatchers.argThat(d -> "EUR_CZK_CUSTOMER".equals(d.getKey()) && "24.5".equals(d.getValue())));
        verify(configurationService, times(1)).saveConfiguration(any());
    }

    @Test
    void put_eurCzkCustomerOutOfRange_returns400() throws Exception {
        mvc.perform(put("/pofil/exchange-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"eurCzkCustomer\":50}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Kurz EUR→CZK pro zákazníky musí být v rozmezí 15–40"));
        verify(configurationService, never()).saveConfiguration(any());
    }
}
