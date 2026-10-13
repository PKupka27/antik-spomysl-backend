package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import cz.antik.newsletter.configuration.JwtUtils;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.service.UserDetailsServiceImpl;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import cz.antik.newsletter.service.pofil.PFLUserService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security integration tests for /pofil/** endpoints using the real Spring Security filter chain.
 *
 * <p>{@code @SpringBootTest} boots the full application context (no embedded server). Spring
 * Security's filter chain is applied via {@code MockMvcBuilders.webAppContextSetup()}, so every
 * request goes through the real {@code WebSecurityConfig} rules.
 *
 * <p>Service dependencies are replaced by Mockito mocks via {@code @MockitoBean}; MongoDB and
 * SMTP are not accessed. Admin access is proved by a real JWT generated from the
 * {@code JwtUtils} bean (using the test-profile secret) and passed as {@code Authorization:
 * Bearer <token>} — identical to what a real client would send.
 *
 * <p>{@code @WebMvcTest} and {@code spring-security-test} are not available in Spring Boot 4;
 * this full-context approach is the recommended alternative.
 */
@SpringBootTest
@ActiveProfiles("test")
class PFLSecurityWebMvcTest {

    @Autowired WebApplicationContext wac;
    @Autowired JwtUtils jwtUtils;

    /** Spring Security's filter chain proxy — applied manually to MockMvc so that the real
     *  security rules are exercised (equivalent to spring-security-test's springSecurity()). */
    @Autowired FilterChainProxy springSecurityFilterChain;

    // ─── UserDetailsServiceImpl: mocked so AuthTokenFilter can resolve the admin
    //     username from the JWT without touching MongoDB.
    @MockitoBean UserDetailsServiceImpl userDetailsService;

    // ─── Controller service mocks ─────────────────────────────────────────────
    @MockitoBean PFLUserService userService;
    @MockitoBean PFLOrderService orderService;
    @MockitoBean PFLOrderEmailService orderEmailService;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // Real JWT generated from the test-profile secret — AuthTokenFilter will
        // validate it and call userDetailsService.loadUserByUsername("admin").
        UserDetails adminDetails = User.withUsername("admin")
            .password("irrelevant")
            .roles("ADMIN")
            .build();
        when(userDetailsService.loadUserByUsername("admin")).thenReturn(adminDetails);

        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
            .addFilters(springSecurityFilterChain)
            .build();
    }

    /** Produces a signed JWT for the "admin" username using the test-profile secret. */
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
}
