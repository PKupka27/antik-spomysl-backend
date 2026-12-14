package cz.antik.newsletter.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import cz.antik.newsletter.service.UserDetailsServiceImpl;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AuthTokenFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;

    private final UserDetailsServiceImpl userDetailsService;

    private static final Logger logger = LoggerFactory.getLogger(AuthTokenFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        String jwt = parseJwt(request);
        boolean authenticated = false;
        if (jwt != null) {
            try {
                // validateJwtToken rejects tokens with type=pofil_user (customer cookie tokens)
                if (jwtUtils.validateJwtToken(jwt)) {
                    String username = jwtUtils.getUserNameFromJwtToken(jwt);

                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(userDetails, null,
                                                                                                                 userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    authenticated = true;
                }
            } catch (Exception e) {
                logger.error("Cannot set user authentication: {}", e);
            }
            // Token zákazníka pofilu (type=pofil_user) validateJwtToken záměrně odmítá, ale není to chyba staff tokenu.
            // Takový požadavek pokračuje jako dnes (zákazníka případně ověří PFLUserCookieFilter z cookie).
            if (!authenticated && !isAuthEndpoint(request) && !jwtUtils.validatePflUserToken(jwt)) {
                // Bearer token je poslaný, ale neplatný nebo prošlý. Dřív požadavek tiše pokračoval jako anonym
                // (permitAll endpointy vracely 200 bez půjčovny). 401 spustí refresh tokenu ve FE a zopakování.
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/problem+json");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"status\":401,\"title\":\"Unauthorized\",\"detail\":\"Neplatný nebo prošlý token\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    /** /api/auth/** (signin, refreshtoken, signout, me) musí fungovat i se starým tokenem v hlavičce. */
    private boolean isAuthEndpoint(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/api/auth/");
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");
        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7, headerAuth.length());
        }
        return null;
    }
}
