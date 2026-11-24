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
import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.service.pofil.PFLNotFoundException;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import cz.antik.newsletter.service.pofil.PFLPaymentNotAvailableException;
import cz.antik.newsletter.service.pofil.PFLShippingNotAvailableException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PFLOrderControllerTest {

    @Mock PFLOrderService orderService;
    @Mock PFLOrderEmailService orderEmailService;

    @InjectMocks PFLOrderController controller;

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

    // ─── createOrder ──────────────────────────────────────────────────────────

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
    void createOrder_quantity1000_returns400() throws Exception {
        PFLCreateOrderRequest req = validRequest();
        req.setItems(List.of(PFLOrderItemDTO.builder().pofilId(1).quantity(1000).build()));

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
    void createOrder_valid_returns201() throws Exception {
        when(orderService.createOrder(any())).thenReturn(new PFLOrderDTO());

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest())))
            .andExpect(status().isCreated());
    }

    @Test
    void createOrder_paymentNotAvailable_returns400WithDetail_noMessageField() throws Exception {
        when(orderService.createOrder(any())).thenThrow(new PFLPaymentNotAvailableException(
            "Osobní odběr lze zaplatit pouze hotově při převzetí."));

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest())))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("PAYMENT_NOT_AVAILABLE"))
            .andExpect(jsonPath("$.detail").value("Osobní odběr lze zaplatit pouze hotově při převzetí."))
            .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void createOrder_shippingNotAvailable_returns400WithDetail() throws Exception {
        when(orderService.createOrder(any())).thenThrow(new PFLShippingNotAvailableException(
            "Cenné psaní posíláme jen v rámci České republiky."));

        mockMvc.perform(post("/pofil/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest())))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("SHIPPING_NOT_AVAILABLE"))
            .andExpect(jsonPath("$.detail").value("Cenné psaní posíláme jen v rámci České republiky."))
            .andExpect(jsonPath("$.message").doesNotExist());
    }

    // ─── getOrder (public, token-protected) ───────────────────────────────────

    private PFLOrderDTO orderWithToken(String token) {
        PFLOrderDTO dto = new PFLOrderDTO();
        dto.setOrderNumber("202600001");
        dto.setAccessToken(token);
        return dto;
    }

    @Test
    void getOrder_correctToken_returns200() throws Exception {
        when(orderService.getOrderByNumber("202600001")).thenReturn(Optional.of(orderWithToken("secret-token")));

        mockMvc.perform(get("/pofil/orders/202600001").param("token", "secret-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderNumber").value("202600001"));
    }

    @Test
    void getOrder_wrongToken_returns404() throws Exception {
        when(orderService.getOrderByNumber("202600001")).thenReturn(Optional.of(orderWithToken("secret-token")));

        mockMvc.perform(get("/pofil/orders/202600001").param("token", "wrong"))
            .andExpect(status().isNotFound());
    }

    @Test
    void getOrder_missingToken_returns404() throws Exception {
        when(orderService.getOrderByNumber("202600001")).thenReturn(Optional.of(orderWithToken("secret-token")));

        mockMvc.perform(get("/pofil/orders/202600001"))
            .andExpect(status().isNotFound());
    }

    @Test
    void getOrder_orderWithoutStoredToken_returns404() throws Exception {
        when(orderService.getOrderByNumber("202600001")).thenReturn(Optional.of(orderWithToken(null)));

        mockMvc.perform(get("/pofil/orders/202600001").param("token", ""))
            .andExpect(status().isNotFound());
    }

    @Test
    void getOrder_nonExistentOrder_returns404() throws Exception {
        when(orderService.getOrderByNumber("999")).thenReturn(Optional.empty());

        mockMvc.perform(get("/pofil/orders/999").param("token", "anything"))
            .andExpect(status().isNotFound());
    }

    @Test
    void tokenMatches_handlesNullsAndMismatch() {
        org.junit.jupiter.api.Assertions.assertTrue(PFLOrderController.tokenMatches("abc", "abc"));
        org.junit.jupiter.api.Assertions.assertFalse(PFLOrderController.tokenMatches("abd", "abc"));
        org.junit.jupiter.api.Assertions.assertFalse(PFLOrderController.tokenMatches("ab", "abc"));
        org.junit.jupiter.api.Assertions.assertFalse(PFLOrderController.tokenMatches(null, "abc"));
        org.junit.jupiter.api.Assertions.assertFalse(PFLOrderController.tokenMatches("", ""));
        org.junit.jupiter.api.Assertions.assertFalse(PFLOrderController.tokenMatches("abc", null));
    }

    // ─── updateStatus ─────────────────────────────────────────────────────────

    /**
     * PATCH without "status" key → service receives null → IllegalArgumentException → 400.
     */
    @Test
    void updateStatus_missingStatusField_returns400() throws Exception {
        when(orderService.updateStatus(anyString(), eq(null), any(), any(), anyBoolean(), any()))
            .thenThrow(new IllegalArgumentException("Unknown or missing status: null"));

        mockMvc.perform(patch("/pofil/orders/202600001/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("note", "no status provided"))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    /**
     * Non-existent order → PFLNotFoundException → 404.
     */
    @Test
    void updateStatus_orderNotFound_returns404() throws Exception {
        when(orderService.updateStatus(eq("NONEXISTENT"), anyString(), any(), any(), anyBoolean(), any()))
            .thenThrow(new PFLNotFoundException("Order not found: NONEXISTENT"));

        mockMvc.perform(patch("/pofil/orders/NONEXISTENT/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CONFIRMED"))))
            .andExpect(status().isNotFound());
    }

    /**
     * Concurrent cancel (IllegalStateException from service) → 409.
     */
    @Test
    void updateStatus_concurrentChange_returns409() throws Exception {
        when(orderService.updateStatus(anyString(), eq("CANCELLED"), any(), any(), anyBoolean(), any()))
            .thenThrow(new IllegalStateException("Concurrent status change"));

        mockMvc.perform(patch("/pofil/orders/202600001/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CANCELLED"))))
            .andExpect(status().isConflict());
    }

    // ─── send-email ───────────────────────────────────────────────────────────

    /**
     * POST send-email with templateKey → delegates to emailService with that key.
     */
    @Test
    void sendEmail_valid_returns204() throws Exception {
        mockMvc.perform(post("/pofil/orders/202600001/send-email")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("templateKey", "ORDER_CONFIRMED"))))
            .andExpect(status().isNoContent());
    }

    /**
     * Template not found (IllegalArgumentException from service) → 400.
     */
    @Test
    void sendEmail_templateNotFound_returns400() throws Exception {
        doThrow(new IllegalArgumentException("Email template not found: UNKNOWN"))
            .when(orderEmailService).sendOrderEmail(anyString(), eq("UNKNOWN"));

        mockMvc.perform(post("/pofil/orders/202600001/send-email")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("templateKey", "UNKNOWN"))))
            .andExpect(status().isBadRequest());
    }
}
