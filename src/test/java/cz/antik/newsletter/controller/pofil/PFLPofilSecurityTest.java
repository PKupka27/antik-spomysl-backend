package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import cz.antik.newsletter.service.pofil.PFLProductService;
import cz.antik.newsletter.service.pofil.PFLUserService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controller smoke tests for /pofil/** endpoints using standalone MockMvc (no security filter).
 *
 * <p>These tests verify that controllers wire correctly and return expected responses when
 * services cooperate. Security access-control is exercised separately in
 * {@link PFLSecurityWebMvcTest} which uses {@code @WebMvcTest} with the real filter chain.
 */
@ExtendWith(MockitoExtension.class)
class PFLPofilSecurityTest {

    @Mock private PFLOrderService orderService;
    @Mock private PFLOrderEmailService orderEmailService;
    @Mock private PFLUserService userService;
    @Mock private PFLProductService productService;

    @InjectMocks private PFLOrderController orderController;
    @InjectMocks private PFLUserController userController;
    @InjectMocks private PFLProductController productController;

    private MockMvc orderMvc;
    private MockMvc userMvc;
    private MockMvc productMvc;

    @BeforeEach
    void setUp() {
        PFLRestControllerAdvice advice = new PFLRestControllerAdvice();
        orderMvc   = MockMvcBuilders.standaloneSetup(orderController).setControllerAdvice(advice).build();
        userMvc    = MockMvcBuilders.standaloneSetup(userController).setControllerAdvice(advice).build();
        productMvc = MockMvcBuilders.standaloneSetup(productController).setControllerAdvice(advice).build();
    }

    @Test
    void anonymous_confirmUser_returns200() throws Exception {
        when(userService.confirmUser(eq("xyz"))).thenReturn(true);

        userMvc.perform(get("/pofil/users/confirm/xyz"))
            .andExpect(status().isOk());
    }

    @Test
    void anonymous_getProducts_returns200() throws Exception {
        when(productService.search(any()))
            .thenReturn(PFLProductPageDTO.builder().items(List.of()).total(0L).build());

        productMvc.perform(get("/pofil/products"))
            .andExpect(status().isOk());
    }

    @Test
    void admin_getOrderList_returns200() throws Exception {
        when(orderService.getOrders(anyInt(), anyInt(), any(), any()))
            .thenReturn(PFLOrderPageDTO.builder().items(List.of()).total(0L).build());

        orderMvc.perform(get("/pofil/orders"))
            .andExpect(status().isOk());
    }

    @Test
    void admin_getUsers_returns200() throws Exception {
        when(userService.getUsers(anyInt(), anyInt(), any()))
            .thenReturn(PFLUserPageDTO.builder().items(List.of()).total(0L).build());

        userMvc.perform(get("/pofil/users"))
            .andExpect(status().isOk());
    }
}
