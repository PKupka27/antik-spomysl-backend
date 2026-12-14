package cz.antik.newsletter.configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;

import java.nio.charset.StandardCharsets;
import java.util.List;

import cz.antik.newsletter.service.UserDetailsServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link AuthTokenFilter}: a Bearer token that is sent but invalid/expired must give 401
 * (so the FE interceptor refreshes it), instead of silently continuing as an anonymous request.
 */
class AuthTokenFilterTest {

    private static final String VALID = "valid-staff-token";
    private static final String EXPIRED = "expired-token";
    private static final String PFL_USER = "pofil-user-token";

    private JwtUtils jwtUtils;
    private UserDetailsServiceImpl userDetailsService;
    private AuthTokenFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        jwtUtils = mock(JwtUtils.class);
        userDetailsService = mock(UserDetailsServiceImpl.class);
        filter = new AuthTokenFilter(jwtUtils, userDetailsService);

        when(jwtUtils.validateJwtToken(VALID)).thenReturn(true);
        when(jwtUtils.getUserNameFromJwtToken(VALID)).thenReturn("filmar");
        when(userDetailsService.loadUserByUsername("filmar"))
            .thenReturn(new User("filmar", "x", List.of(new SimpleGrantedAuthority("ROLE_RENTAL"))));

        when(jwtUtils.validateJwtToken(EXPIRED)).thenReturn(false);
        when(jwtUtils.validatePflUserToken(EXPIRED)).thenReturn(false);

        when(jwtUtils.validateJwtToken(PFL_USER)).thenReturn(false);
        when(jwtUtils.validatePflUserToken(PFL_USER)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static MockHttpServletRequest request(String method, String uri, String token) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        if (token != null) {
            request.addHeader("Authorization", "Bearer " + token);
        }
        return request;
    }

    // 1
    @Test
    void filterWithoutAuthorization_continuesAsAnonymous() throws Exception {
        MockHttpServletRequest request = request("POST", "/products/filter", null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(jwtUtils, never()).validateJwtToken(anyString());
    }

    @Test
    void nonBearerAuthorization_continuesAsAnonymous() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/products/filter");
        request.addHeader("Authorization", "Basic Zm9vOmJhcg==");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    // 2
    @Test
    void filterWithExpiredBearer_returns401() throws Exception {
        MockHttpServletRequest request = request("POST", "/products/filter", EXPIRED);
        request.setContent("{\"fromAdmin\":false}".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("Neplatný nebo prošlý token");
        assertThat(chain.getRequest()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void bearerWhoseUserCannotBeLoaded_returns401() throws Exception {
        when(jwtUtils.validateJwtToken("orphan")).thenReturn(true);
        when(jwtUtils.getUserNameFromJwtToken("orphan")).thenReturn("smazany");
        when(userDetailsService.loadUserByUsername("smazany"))
            .thenThrow(new org.springframework.security.core.userdetails.UsernameNotFoundException("x"));
        MockHttpServletRequest request = request("POST", "/products/filter", "orphan");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    // 3
    @Test
    void filterWithValidStaffBearer_setsAuthenticationAndContinues() throws Exception {
        MockHttpServletRequest request = request("POST", "/products/filter", VALID);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("filmar");
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_RENTAL");
    }

    // 4
    @Test
    void refreshTokenWithExpiredBearer_continues() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/auth/refreshtoken", EXPIRED);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void signinWithExpiredBearerAndContextPath_continues() throws Exception {
        MockHttpServletRequest request = request("POST", "/ctx/api/auth/signin", EXPIRED);
        request.setContextPath("/ctx");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    // 5
    @Test
    void similarWithExpiredBearer_returns401() throws Exception {
        MockHttpServletRequest request = request("GET", "/products/similar/abc123", EXPIRED);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }

    // 6
    @Test
    void pofilWithPflUserBearer_continues() throws Exception {
        MockHttpServletRequest request = request("GET", "/pofil/products", PFL_USER);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    // 7
    @Test
    void filterFromAdminWithInvalidBearer_returns401() throws Exception {
        MockHttpServletRequest request = request("POST", "/products/filter", "garbage");
        request.setContent("{\"fromAdmin\":true}".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }
}
