package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.repository.pofil.PFLArchivedProductRepository;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.model.pofil.mappers.PFLArchivedProductMapper;
import cz.antik.newsletter.service.pofil.PFLNotFoundException;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import cz.antik.newsletter.service.pofil.PFLProductService;
import cz.antik.newsletter.service.pofil.PFLUserService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Acceptance tests for pagination and query-length validation across pofil controllers.
 *
 * <p>Chosen behaviour (see {@link PFLPageParams}): out-of-range values return HTTP 400
 * rather than being silently clamped. This makes API misuse explicit and debuggable.
 *
 * <p>Covered:
 * <ul>
 *   <li>size=5000 → 400 (GET /pofil/products, /pofil/orders, /pofil/users, /pofil/archived-products)</li>
 *   <li>page=200000 → 400 (page × size exceeds 100 000 limit)</li>
 *   <li>size=0 → 400</li>
 *   <li>page=-1 → 400</li>
 *   <li>size=100, page=1000 → page × size = 100 000 → OK (boundary)</li>
 *   <li>size=100, page=1001 → page × size = 100 100 → 400</li>
 *   <li>query longer than 100 chars → 400</li>
 *   <li>PATCH /pofil/orders/{nonexistent}/status → 404</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class PFLPaginationValidationTest {

    // ── Products ──────────────────────────────────────────────────────────────

    @Mock PFLProductService productService;
    @InjectMocks PFLProductController productController;

    MockMvc productMvc;

    // ── Orders ────────────────────────────────────────────────────────────────

    @Mock PFLOrderService orderService;
    @Mock PFLOrderEmailService orderEmailService;
    @InjectMocks PFLOrderController orderController;

    MockMvc orderMvc;

    // ── Users ─────────────────────────────────────────────────────────────────

    @Mock PFLUserService userService;
    @InjectMocks PFLUserController userController;

    MockMvc userMvc;

    // ── Archived products ─────────────────────────────────────────────────────

    @Mock PFLArchivedProductRepository archivedRepo;
    @Mock PFLCategoryRepository categoryRepo;
    @Mock PFLArchivedProductMapper archivedMapper;
    @InjectMocks PFLArchivedProductController archivedController;

    MockMvc archivedMvc;

    // ─────────────────────────────────────────────────────────────────────────

    final ObjectMapper objectMapper = new ObjectMapper();
    final PFLRestControllerAdvice advice = new PFLRestControllerAdvice();

    @BeforeEach
    void setUp() {
        productMvc  = MockMvcBuilders.standaloneSetup(productController).setControllerAdvice(advice).build();
        orderMvc    = MockMvcBuilders.standaloneSetup(orderController).setControllerAdvice(advice).build();
        userMvc     = MockMvcBuilders.standaloneSetup(userController).setControllerAdvice(advice).build();
        archivedMvc = MockMvcBuilders.standaloneSetup(archivedController).setControllerAdvice(advice).build();
    }

    // ── size validation ───────────────────────────────────────────────────────

    /** Acceptance: size=5000 → 400 (GET /pofil/products) */
    @Test
    void products_sizeExceedsMax_returns400() throws Exception {
        productMvc.perform(get("/pofil/products").param("size", "5000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void orders_sizeExceedsMax_returns400() throws Exception {
        orderMvc.perform(get("/pofil/orders").param("size", "5000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void users_sizeExceedsMax_returns400() throws Exception {
        userMvc.perform(get("/pofil/users").param("size", "5000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void archived_sizeExceedsMax_returns400() throws Exception {
        archivedMvc.perform(get("/pofil/archived-products").param("size", "5000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void products_sizeZero_returns400() throws Exception {
        productMvc.perform(get("/pofil/products").param("size", "0"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void products_sizeNegative_returns400() throws Exception {
        productMvc.perform(get("/pofil/products").param("size", "-1"))
            .andExpect(status().isBadRequest());
    }

    // ── page validation ───────────────────────────────────────────────────────

    /** Acceptance: page=200000 → 400 (page × default_size = 200000 × 30 > 100 000) */
    @Test
    void products_pageTooDeep_returns400() throws Exception {
        productMvc.perform(get("/pofil/products").param("page", "200000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void orders_pageTooDeep_returns400() throws Exception {
        orderMvc.perform(get("/pofil/orders").param("page", "200000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void products_pageNegative_returns400() throws Exception {
        productMvc.perform(get("/pofil/products").param("page", "-1"))
            .andExpect(status().isBadRequest());
    }

    // ── boundary: page × size = 100 000 is accepted ───────────────────────────

    @Test
    void products_pageTimeSizeAtBoundary_returns200() throws Exception {
        when(productService.search(any())).thenReturn(new PFLProductPageDTO());
        // page=1000, size=100 → 1000 × 100 = 100 000 → OK
        productMvc.perform(get("/pofil/products")
                .param("page", "1000")
                .param("size", "100"))
            .andExpect(status().isOk());
    }

    @Test
    void products_pageTimeSizeOverBoundary_returns400() throws Exception {
        // page=1001, size=100 → 1001 × 100 = 100 100 → 400
        productMvc.perform(get("/pofil/products")
                .param("page", "1001")
                .param("size", "100"))
            .andExpect(status().isBadRequest());
    }

    // ── query length validation ───────────────────────────────────────────────

    @Test
    void products_queryTooLong_returns400() throws Exception {
        String longQuery = "x".repeat(101);
        productMvc.perform(get("/pofil/products").param("query", longQuery))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void users_queryTooLong_returns400() throws Exception {
        String longQuery = "a".repeat(101);
        userMvc.perform(get("/pofil/users").param("query", longQuery))
            .andExpect(status().isBadRequest());
    }

    @Test
    void archived_queryTooLong_returns400() throws Exception {
        String longQuery = "b".repeat(101);
        archivedMvc.perform(get("/pofil/archived-products").param("query", longQuery))
            .andExpect(status().isBadRequest());
    }

    @Test
    void orders_queryTooLong_returns400() throws Exception {
        String longQuery = "c".repeat(101);
        orderMvc.perform(get("/pofil/orders").param("q", longQuery))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void products_queryAtMaxLength_returns200() throws Exception {
        when(productService.search(any())).thenReturn(new PFLProductPageDTO());
        String maxQuery = "q".repeat(100);
        productMvc.perform(get("/pofil/products").param("query", maxQuery))
            .andExpect(status().isOk());
    }

    // ── 404 for non-existent order (acceptance criterion) ─────────────────────

    /**
     * Acceptance: PATCH /pofil/orders/{nonexistent}/status → 404.
     * PFLNotFoundException thrown by service is mapped to 404 by PFLRestControllerAdvice.
     */
    @Test
    void updateStatus_nonExistentOrder_returns404() throws Exception {
        when(orderService.updateStatus(eq("NONEXISTENT"), anyString(), any(), any(), anyBoolean(), any()))
            .thenThrow(new PFLNotFoundException("Order not found: NONEXISTENT"));

        orderMvc.perform(patch("/pofil/orders/NONEXISTENT/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CONFIRMED"))))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").exists());
    }

    // ── 500 includes traceId ──────────────────────────────────────────────────

    @Test
    void products_unexpectedError_returns500WithTraceId() throws Exception {
        when(productService.search(any())).thenThrow(new RuntimeException("DB unavailable"));

        productMvc.perform(get("/pofil/products"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.error").value("INTERNAL"))
            .andExpect(jsonPath("$.traceId").exists());
    }
}
