package cz.antik.newsletter.controller.pofil;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PFLOrderControllerTest {

    @Mock
    PFLOrderService orderService;
    @Mock
    PFLOrderEmailService orderEmailService;

    @InjectMocks
    PFLOrderController controller;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setValidator(validator)
            .setControllerAdvice(new PFLRestControllerAdvice())
            .build();
    }

    private PFLCreateOrderRequest validRequest() {
        PFLOrderItemDTO item = PFLOrderItemDTO.builder().pofilId(1).quantity(1).build();
        return PFLCreateOrderRequest.builder()
            .customerName("Jan Novák")
            .customerEmail("jan@example.com")
            .customerPhone("+420777000111")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("CZ")
            .items(List.of(item))
            .shippingOptionId(1)
            .paymentOptionId(1)
            .termsAccepted(true)
            .build();
    }

    @Test
    void createOrder_emptyItems_returns400() throws Exception {
        PFLCreateOrderRequest req = validRequest();
        req.setItems(List.of());

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION"));

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrder_invalidEmail_returns400() throws Exception {
        PFLCreateOrderRequest req = validRequest();
        req.setCustomerEmail("not-an-email");

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION"))
            .andExpect(jsonPath("$.fields.customerEmail").exists());

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrder_quantityTwo_returns400() throws Exception {
        PFLCreateOrderRequest req = validRequest();
        req.setItems(List.of(PFLOrderItemDTO.builder().pofilId(1).quantity(2).build()));

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION"));

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrder_termsAcceptedFalse_returns400() throws Exception {
        PFLCreateOrderRequest req = validRequest();
        req.setTermsAccepted(false);

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION"))
            .andExpect(jsonPath("$.fields.termsAccepted").exists());

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrder_duplicatePofilId_returns400() throws Exception {
        when(orderService.createOrder(any())).thenThrow(new IllegalArgumentException("Duplicate pofilIds: [1]"));

        PFLCreateOrderRequest req = validRequest();
        req.setItems(List.of(
            PFLOrderItemDTO.builder().pofilId(1).quantity(1).build(),
            PFLOrderItemDTO.builder().pofilId(1).quantity(1).build()
        ));

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void createOrder_valid_returns200() throws Exception {
        when(orderService.createOrder(any())).thenReturn(new PFLOrderDTO());

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest())))
            .andExpect(status().isOk());
    }
}
