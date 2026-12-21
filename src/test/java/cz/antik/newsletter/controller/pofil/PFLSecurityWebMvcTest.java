package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.configuration.AppPofilAuthProperties;
import cz.antik.newsletter.configuration.AuthEntryPointJwt;
import cz.antik.newsletter.configuration.AuthTokenFilter;
import cz.antik.newsletter.configuration.JwtProperties;
import cz.antik.newsletter.configuration.JwtUtils;
import cz.antik.newsletter.configuration.PFLUserCookieFilter;
import cz.antik.newsletter.configuration.WebSecurityConfig;
import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import cz.antik.newsletter.service.UserDetailsServiceImpl;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import cz.antik.newsletter.service.pofil.PFLUserService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security integration tests for /pofil/** endpoints using the real Spring Security filter chain.
 *
 * <p>Uses a minimal Spring context ({@code @ContextConfiguration}) that contains only the
 * security infrastructure and the two controllers under test — no MongoDB, no mail, no
 * scheduling. The context is built explicitly via {@link TestConfig} so that {@code @SpringBootTest}
 * (which requires a running MongoDB in CI) is avoided.
 *
 * <p>The real {@link FilterChainProxy} ({@code springSecurityFilterChain}) is added to a
 * standalone {@link MockMvc} so every request is processed by the actual
 * {@link WebSecurityConfig} rules. Admin access is proved via a real JWT generated from
 * {@link JwtUtils} using the hard-coded test secret — identical to what a real client sends.
 *
 * <p>{@code @WebMvcTest} is not available in Spring Boot 4 and {@code spring-security-test}
 * is not a project dependency; this minimal-context approach is the CI-safe alternative.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = PFLSecurityWebMvcTest.TestConfig.class)
class PFLSecurityWebMvcTest {

    /**
     * Minimal Spring context: security infrastructure + two controllers.
     * No Spring Data, no mail, no scheduling — nothing that touches MongoDB.
     */
    @Configuration
    @Import({
        WebSecurityConfig.class,
        AuthEntryPointJwt.class,
        JwtUtils.class,
        AuthTokenFilter.class,
        PFLUserCookieFilter.class,
        PFLUserController.class,
        PFLOrderController.class,
        PFLArchivedProductController.class,
        PFLSoldProductController.class,
        PFLShippingController.class,
        PFLAdminProductController.class,
        PFLAdminCategoryController.class,
        PFLCategoryController.class,
        PFLProductController.class
    })
    static class TestConfig {
        /** Provides the HMAC secret used by JwtUtils without loading application.yml. */
        @org.springframework.context.annotation.Bean
        JwtProperties jwtProperties() {
            // Same secret as application-test.yml — valid BASE64, > 256 bits decoded.
            // pflUserJwtSecret is blank → falls back to jwtSecret (dev/test convenience).
            return new JwtProperties(
                "REMOVEDSECRETREMOVEDSECRETREMOVEDSECRETREMOVEDSECRETREMOVEDSECRE",
                864000000, 864000000L, "");
        }

        /** Provides AppPofilAuthProperties needed by PFLUserCookieFilter in test context. */
        @org.springframework.context.annotation.Bean
        AppPofilAuthProperties appPofilAuthProperties() {
            return new AppPofilAuthProperties("pofil_auth", 2592000, false, false, 7200, true);
        }
    }

    // ─── Security infrastructure ──────────────────────────────────────────────
    // UserDetailsServiceImpl mocked so AuthTokenFilter never touches MongoDB.
    @MockitoBean UserDetailsServiceImpl userDetailsService;
    // PFLUserCookieFilter needs PFLUserRepository — mock to avoid MongoDB dependency.
    @MockitoBean cz.antik.newsletter.repository.pofil.PFLUserRepository pflUserRepository;

    // ─── Controller service mocks ─────────────────────────────────────────────
    @MockitoBean PFLUserService userService;
    @MockitoBean PFLOrderService orderService;
    @MockitoBean PFLOrderEmailService orderEmailService;
    @MockitoBean cz.antik.newsletter.repository.pofil.PFLArchivedProductRepository archivedRepository;
    @MockitoBean cz.antik.newsletter.repository.pofil.PFLCategoryRepository categoryRepository;
    @MockitoBean cz.antik.newsletter.model.pofil.mappers.PFLArchivedProductMapper archivedMapper;
    @MockitoBean PFLShippingConfigRepository shippingConfigRepository;
    @MockitoBean cz.antik.newsletter.repository.pofil.PFLSoldProductRepository soldRepository;
    @MockitoBean cz.antik.newsletter.service.pofil.PFLExchangeRateService exchangeRateService;
    @MockitoBean cz.antik.newsletter.service.pofil.PFLAdminProductService adminProductService;
    @MockitoBean cz.antik.newsletter.service.pofil.PFLProductService productService;
    @MockitoBean cz.antik.newsletter.service.pofil.PFLAdminCategoryService adminCategoryService;
    @MockitoBean cz.antik.newsletter.service.pofil.PFLCategoryService categoryService;

    @Autowired FilterChainProxy springSecurityFilterChain;
    @Autowired JwtUtils jwtUtils;
    @Autowired PFLUserController userController;
    @Autowired PFLOrderController orderController;
    @Autowired PFLArchivedProductController archivedController;
    @Autowired PFLShippingController shippingController;
    @Autowired PFLSoldProductController soldController;
    @Autowired PFLAdminProductController adminProductController;
    @Autowired PFLProductController productController;
    @Autowired PFLAdminCategoryController adminCategoryController;
    @Autowired PFLCategoryController categoryController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // Configure the mock so AuthTokenFilter can resolve the "admin" JWT claim.
        UserDetails adminDetails = User.withUsername("admin")
            .password("irrelevant")
            .roles("ADMIN")
            .build();
        when(userDetailsService.loadUserByUsername("admin")).thenReturn(adminDetails);

        // Standalone MockMvc with the real security filter chain injected.
        // All /pofil/** rules from WebSecurityConfig are enforced.
        mockMvc = MockMvcBuilders
            .standaloneSetup(userController, orderController, archivedController, shippingController, soldController,
                adminProductController, productController, adminCategoryController, categoryController)
            .setControllerAdvice(new PFLRestControllerAdvice())
            .addFilters(springSecurityFilterChain)
            .build();
    }

    /** Signed JWT for "admin" — same algorithm and secret as production auth. */
    private String adminBearerToken() {
        return "Bearer " + jwtUtils.generateTokenFromUsername("admin");
    }

    // ─── GET /pofil/users/confirm/{token} — permitAll ────────────────────────

    @Test
    void anonymous_confirmUser_returns200() throws Exception {
        when(userService.confirmUser(eq("xyz"))).thenReturn(true);

        mockMvc.perform(get("/pofil/users/confirm/xyz"))
            .andExpect(status().isOk());
    }

    // ─── GET /pofil/users — ADMIN only ───────────────────────────────────────

    @Test
    void anonymous_getUsers_returns401() throws Exception {
        mockMvc.perform(get("/pofil/users"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_getUsers_returns200() throws Exception {
        when(userService.getUsers(anyInt(), anyInt(), any()))
            .thenReturn(PFLUserPageDTO.builder().items(List.of()).total(0L).build());

        mockMvc.perform(get("/pofil/users")
                .header("Authorization", adminBearerToken()))
            .andExpect(status().isOk());
    }

    // ─── POST /pofil/orders/{id}/send-email — ADMIN only ─────────────────────

    @Test
    void anonymous_postSendEmail_returns401() throws Exception {
        mockMvc.perform(post("/pofil/orders/1/send-email")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"templateKey\":\"ORDER_CONFIRMED\"}"))
            .andExpect(status().isUnauthorized());
    }

    // ─── GET /pofil/archived-products/{id} — public (SEO: stránka „Prodáno“) ─

    @Test
    void anonymous_getArchivedProductDetail_isNotUnauthorized() throws Exception {
        // repository mock returns Optional.empty → 404, but never 401
        mockMvc.perform(get("/pofil/archived-products/123"))
            .andExpect(status().isNotFound());
    }

    @Test
    void anonymous_listArchivedProducts_returns401() throws Exception {
        mockMvc.perform(get("/pofil/archived-products"))
            .andExpect(status().isUnauthorized());
    }

    // ─── GET /pofil/sold-products — ADMIN only ───────────────────────────────

    @Test
    void anonymous_listSoldProducts_returns401() throws Exception {
        mockMvc.perform(get("/pofil/sold-products"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/pofil/sold-products").param("query", "321115"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_listSoldProducts_returns200() throws Exception {
        when(soldRepository.search(any(), any()))
            .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));

        mockMvc.perform(get("/pofil/sold-products")
                .header("Authorization", adminBearerToken()))
            .andExpect(status().isOk());
    }

    // ─── /pofil/admin/products — ADMIN only ───────────────────────────────────

    @Test
    void anonymous_adminProducts_returns401() throws Exception {
        mockMvc.perform(get("/pofil/admin/products"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/pofil/admin/products/1"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/pofil/admin/products/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_adminProducts_returns200() throws Exception {
        when(adminProductService.search(any(), any(), any(), any(), anyInt(), anyInt()))
            .thenReturn(cz.antik.newsletter.model.pofil.dto.PFLAdminProductPageDTO.builder().items(List.of()).build());
        when(adminProductService.update(eq(1), any()))
            .thenReturn(cz.antik.newsletter.model.pofil.dto.PFLAdminProductDTO.builder().pofilId(1).build());

        mockMvc.perform(get("/pofil/admin/products")
                .header("Authorization", adminBearerToken()))
            .andExpect(status().isOk());
        mockMvc.perform(patch("/pofil/admin/products/1")
                .header("Authorization", adminBearerToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\"}"))
            .andExpect(status().isOk());
    }

    // ─── /pofil/admin/categories — ADMIN only ─────────────────────────────────

    @Test
    void anonymous_adminCategories_returns401() throws Exception {
        mockMvc.perform(get("/pofil/admin/categories"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/pofil/admin/categories/1"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/pofil/admin/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameCs\":\"x\"}"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/pofil/admin/categories/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameCs\":\"x\"}"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/pofil/admin/categories/1"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/pofil/admin/categories/1/recount"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_adminCategories_returns200() throws Exception {
        when(adminCategoryService.list())
            .thenReturn(cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryListDTO.builder().items(List.of()).build());

        mockMvc.perform(get("/pofil/admin/categories")
                .header("Authorization", adminBearerToken()))
            .andExpect(status().isOk());
    }

    @Test
    void anonymous_publicCategory_isNotUnauthorized() throws Exception {
        when(categoryService.findById(1)).thenReturn(Optional.of(
            cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO.builder().id(1).nameCs("POHLEDNICE").build()));

        mockMvc.perform(get("/pofil/categories/1"))
            .andExpect(status().isOk());
    }

    @Test
    void anonymous_publicProducts_stillReturns200() throws Exception {
        when(productService.search(any()))
            .thenReturn(cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO.builder().items(List.of()).build());

        mockMvc.perform(get("/pofil/products"))
            .andExpect(status().isOk());
    }

    // ─── GET /pofil/shipping/countries — public ───────────────────────────────

    @Test
    void anonymous_getShippingCountries_returns200() throws Exception {
        when(shippingConfigRepository.findById("default")).thenReturn(Optional.empty());
        mockMvc.perform(get("/pofil/shipping/countries"))
            .andExpect(status().isOk());
    }

    // ─── GET /pofil/shipping/config — ADMIN only ──────────────────────────────

    @Test
    void anonymous_getShippingConfig_returns401() throws Exception {
        mockMvc.perform(get("/pofil/shipping/config"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_getShippingConfig_returns200() throws Exception {
        PFLShippingConfigDAO config = PFLShippingConfigDAO.builder()
            .id("default")
            .countries(List.of())
            .updatedAt(0L)
            .updatedBy("test")
            .build();
        when(shippingConfigRepository.findById("default")).thenReturn(Optional.of(config));
        mockMvc.perform(get("/pofil/shipping/config")
                .header("Authorization", adminBearerToken()))
            .andExpect(status().isOk());
    }

    // ─── PUT /pofil/shipping/config — ADMIN only ──────────────────────────────

    @Test
    void anonymous_putShippingConfig_returns401() throws Exception {
        mockMvc.perform(put("/pofil/shipping/config")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"countries\":[]}"))
            .andExpect(status().isUnauthorized());
    }
}
