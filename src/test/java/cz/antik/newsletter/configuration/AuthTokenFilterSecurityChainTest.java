package cz.antik.newsletter.configuration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.service.UserDetailsServiceImpl;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link AuthTokenFilter} inside the real {@link WebSecurityConfig} chain: an invalid Bearer gives 401
 * and the CORS headers are still present (CorsFilter runs before AuthTokenFilter), so the browser
 * hands the 401 to the FE interceptor instead of reporting a CORS error.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AuthTokenFilterSecurityChainTest.TestConfig.class)
class AuthTokenFilterSecurityChainTest {

    private static final String WEB_ORIGIN = "https://www.antik-spomysl.cz";

    @Configuration
    @Import({ WebSecurityConfig.class, AuthEntryPointJwt.class, JwtUtils.class, AuthTokenFilter.class,
        PFLUserCookieFilter.class })
    static class TestConfig {
        @Bean
        JwtProperties jwtProperties() {
            return new JwtProperties(
                "REMOVEDSECRETREMOVEDSECRETREMOVEDSECRETREMOVEDSECRETREMOVEDSECRE",
                864000000, 864000000L, "");
        }

        @Bean
        AppPofilAuthProperties appPofilAuthProperties() {
            return new AppPofilAuthProperties("pofil_auth", 2592000, false, false, 7200, true);
        }
    }

    /** Stand-in endpoints with the same paths and security rules as the real controllers. */
    @RestController
    static class StubController {
        @PostMapping("/products/filter")
        String filter(Authentication authentication) {
            return authentication == null ? "anonymous" : authentication.getName();
        }

        @GetMapping("/products/similar/{id}")
        String similar() {
            return "ok";
        }

        @PostMapping("/api/auth/refreshtoken")
        String refresh() {
            return "refreshed";
        }
    }

    @MockitoBean UserDetailsServiceImpl userDetailsService;
    @MockitoBean cz.antik.newsletter.repository.pofil.PFLUserRepository pflUserRepository;

    @Autowired FilterChainProxy springSecurityFilterChain;
    @Autowired JwtUtils jwtUtils;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(userDetailsService.loadUserByUsername("filmar"))
            .thenReturn(User.withUsername("filmar").password("x").roles("RENTAL").build());
        mockMvc = MockMvcBuilders.standaloneSetup(new StubController())
            .addFilters(springSecurityFilterChain)
            .build();
    }

    @Test
    void invalidBearer_returns401WithCorsHeaders() throws Exception {
        mockMvc.perform(post("/products/filter")
                            .header("Origin", WEB_ORIGIN)
                            .header("Authorization", "Bearer x")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fromAdmin\":false}"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void invalidBearerOnSimilar_returns401() throws Exception {
        mockMvc.perform(get("/products/similar/abc").header("Origin", WEB_ORIGIN).header("Authorization", "Bearer x"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN));
    }

    @Test
    void noBearer_returns200AsAnonymous() throws Exception {
        mockMvc.perform(post("/products/filter").header("Origin", WEB_ORIGIN)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"fromAdmin\":false}"))
            .andExpect(status().isOk())
            .andExpect(content().string("anonymous"))
            .andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN));
    }

    @Test
    void validBearer_returns200Authenticated() throws Exception {
        mockMvc.perform(post("/products/filter")
                            .header("Authorization", "Bearer " + jwtUtils.generateTokenFromUsername("filmar"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"fromAdmin\":false}"))
            .andExpect(status().isOk())
            .andExpect(content().string("filmar"));
    }

    @Test
    void invalidBearerOnRefreshToken_passesFilter() throws Exception {
        mockMvc.perform(post("/api/auth/refreshtoken").header("Authorization", "Bearer x")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"neplatny\"}"))
            .andExpect(status().isOk())
            .andExpect(content().string("refreshed"));
    }

    @Test
    void preflightWithInvalidBearerHeaderNameOnly_isAnsweredByCors() throws Exception {
        // Preflight never carries the Authorization value, only its name in Access-Control-Request-Headers.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/products/filter")
                            .header("Origin", WEB_ORIGIN)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN));
    }
}
