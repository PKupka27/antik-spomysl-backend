package cz.antik.newsletter.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.List;

import cz.antik.newsletter.service.UserDetailsServiceImpl;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class WebSecurityConfig {

    private final UserDetailsServiceImpl userDetailsService;

    private final AuthEntryPointJwt unauthorizedHandler;

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AuthTokenFilter authTokenFilter,
                                           PFLUserCookieFilter pflUserCookieFilter) throws Exception {
        http
            .cors(cors -> cors.configurationSource(request -> {
                var config = new org.springframework.web.cors.CorsConfiguration();
                config.setAllowedOriginPatterns(List.of(
                    "http://localhost:4200",
                    "http://localhost:4000",
                    "http://localhost:4201",
                    "http://localhost:3000",
                    "http://localhost:3001",
                    "https://antik-spomysl.cz",
                    "https://www.antik-spomysl.cz",
                    "https://app.antik-be.cz",
                    "http://89.168.106.167:3000",
                    "https://ssrchange.d2rqxrrsmvw8fl.amplifyapp.com",
                    "https://pofil.cz",
                    "https://www.pofil.cz",
                    "https://main.dhxx479owz20u.amplifyapp.com",
                    // Výkupy (příjemky) – samostatná aplikace; http://localhost:4200 je výše
                    "https://vykup.antik-spomysl.cz"
                ));
                config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE","PATCH", "OPTIONS"));
                config.setAllowedHeaders(List.of("*"));
                config.setAllowCredentials(true);
                return config;
            }))
            .csrf(csrf -> csrf.disable())
            .exceptionHandling(exception -> exception.authenticationEntryPoint(unauthorizedHandler))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth ->
                                       // ─── Admin auth: only login / token refresh / logout are public ─────
                                       auth.requestMatchers(HttpMethod.POST, "/api/auth/signin").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/api/auth/refreshtoken").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/api/auth/signout").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/api/auth/me").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/api/auth/signup").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.PUT, "/api/auth/role/**").hasRole("ADMIN")
                                           .requestMatchers("/api/auth/**").hasRole("ADMIN")
                                           .requestMatchers("/api/users/**").hasRole("ADMIN")
                                           // Presigned S3 upload URL — jen admin (navíc @PreAuthorize v controlleru)
                                           .requestMatchers("/api/uploads/**").hasRole("ADMIN")
                                           // Výkupy (příjemky) — jen admin (navíc @PreAuthorize v controlleru)
                                           .requestMatchers("/api/vykup/**").hasRole("ADMIN")
//                                           .requestMatchers("/artregional/**").hasRole("ARTREGIONAL")
                                           .requestMatchers("/ai/**").hasRole("ADMIN")
                                           .requestMatchers("/sample/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/products").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/products/new").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/text-editor").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/categories/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.PATCH, "/categories/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.DELETE, "/categories/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/scanner-password/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.PUT, "/products/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.DELETE, "/products/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.PATCH, "/products/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.GET, "/product-lists/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.DELETE, "/product-lists/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/products/filter").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/product-lists/**").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/artregional/products").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/artregional/products/**").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/artregional/orders").permitAll()
                                           // GraphQL endpoint (spring.graphql.path) — veřejný katalog artregional-fe
                                           .requestMatchers("/artregional/graphql").permitAll()
                                           // ─── Artregional: vše ostatní (správa v antik-admin-fe) ──────────────
                                           .requestMatchers("/artregional/**").hasAnyRole("ADMIN", "ARTREGIONAL")
                                           .requestMatchers(HttpMethod.POST, "/registrations/confirm").hasRole("ADMIN")
                                           .requestMatchers("/reservations/**").hasRole("ADMIN")
                                           .requestMatchers("/customers/**").hasRole("ADMIN")
                                           .requestMatchers("/configurations/**").hasRole("ADMIN")
                                           .requestMatchers("/sold-products/**").hasRole("ADMIN")
                                           .requestMatchers("/upload/**").hasRole("ADMIN")
                                           .requestMatchers("/translation/**").hasRole("ADMIN")
                                           // ─── Pofil: public ──────────────────────────────────────────────────
                                           .requestMatchers(HttpMethod.GET, "/pofil/products/**").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/pofil/categories/**").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/pofil/exchange-rates").permitAll()
                                           // SEO: detail prodané (archivované) pohlednice musí být veřejný, jinak staré URL vrací 404
                                           .requestMatchers(HttpMethod.GET, "/pofil/archived-products/*").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/pofil/orders/shipping-options").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/pofil/orders/payment-options").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/pofil/shipping/countries").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/pofil/orders").permitAll()
                                           // ─── Pofil: auth endpoints ───────────────────────────────────────────
                                           .requestMatchers(HttpMethod.POST, "/pofil/auth/register").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/pofil/auth/login").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/pofil/auth/logout").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/pofil/auth/forgot-password").permitAll()
                                           .requestMatchers(HttpMethod.POST, "/pofil/auth/reset-password").permitAll()
                                           .requestMatchers(HttpMethod.GET, "/pofil/auth/me").hasRole("POFIL_USER")
                                           // ─── Pofil: admin ───────────────────────────────────────────────────
                                           .requestMatchers(HttpMethod.GET, "/pofil/orders").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/pofil/orders/*/send-email").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.PATCH, "/pofil/orders/*/status").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.POST, "/pofil/orders/*/complete").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.GET, "/pofil/users/confirm/*").permitAll()
                                           .requestMatchers("/pofil/users/**").hasRole("ADMIN")
                                           .requestMatchers("/pofil/email-templates/**").hasRole("ADMIN")
                                           .requestMatchers(HttpMethod.PUT, "/pofil/exchange-rates").hasRole("ADMIN")
                                           .requestMatchers("/pofil/archived-products/**").hasRole("ADMIN")
                                           // Prodané (nové prodeje z pflProducts) — jen admin; pozor, nesplést s antik /sold-products/**
                                           .requestMatchers("/pofil/sold-products/**").hasRole("ADMIN")
                                           .requestMatchers("/pofil/sold-products").hasRole("ADMIN")
                                           // Pofil admin: výpis všech stavů a editace produktů
                                           .requestMatchers("/pofil/admin/**").hasRole("ADMIN")
                                           // ─── Pofil: order detail — controller enforces token or ADMIN ───────
                                           .requestMatchers(HttpMethod.GET, "/pofil/orders/*").permitAll()
                                           // ─── Pofil: remaining catch-all → ADMIN ─────────────────────────────
                                           .requestMatchers("/pofil/**").hasRole("ADMIN")
                                           .anyRequest().permitAll()
            );

        http.authenticationProvider(authenticationProvider());
        // Admin Bearer-token filter runs first, then pofil customer cookie filter
        http.addFilterBefore(authTokenFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterAfter(pflUserCookieFilter, AuthTokenFilter.class);

        return http.build();
    }

}