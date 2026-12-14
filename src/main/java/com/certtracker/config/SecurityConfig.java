package com.certtracker.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final AuthTokenFilter authTokenFilter;

    @Value("${cors.allowed.origins:http://localhost:8080,http://127.0.0.1:8080,http://localhost:5500,http://127.0.0.1:5500,http://localhost:5501,http://127.0.0.1:5501,https://certtracker-production.up.railway.app}")
    private List<String> corsAllowedOrigins;

    public SecurityConfig(AuthTokenFilter authTokenFilter) {
        this.authTokenFilter = authTokenFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"message\":\"Authentication required. Please sign in.\"}");
                        })
                        .accessDeniedHandler((req, res, accessEx) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"message\":\"Access denied. Insufficient permissions.\"}");
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        // Static resources & landing page
                        .requestMatchers(
                                "/",
                                "/*.html",
                                "/install.ps1",
                                "/favicon.ico",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/error"
                        ).permitAll()
                        // Public auth & OTP password reset endpoints
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/api/auth/reset-local-password",
                                "/api/auth/logout"
                        ).permitAll()
                        // Health check
                        .requestMatchers(HttpMethod.GET, "/api/resources/health").permitAll()
                        // AI analysis endpoints (read-only, permit all)
                        .requestMatchers(HttpMethod.POST, "/api/ai/**").permitAll()
                        // Read-only monitoring & dashboard GET feeds
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/dashboard/**",
                                "/api/monitoring/**",
                                "/api/websites",
                                "/api/websites/*",
                                "/api/resources/certificates/*/renewal-history",
                                "/api/resources/certificates/*/history",
                                "/api/universal-resources/reports/**",
                                "/api/servers",
                                "/api/servers/metrics",
                                "/api/endpoints",
                                "/api/endpoints/*",
                                "/network-devices",
                                "/api/common-alerts",
                                "/api/api-alerts/**",
                                "/api/server-alerts/**",
                                "/api/website-alerts/**",
                                "/api/endpoint-alerts/**",
                                "/api/application-alerts/**",
                                "/network-alerts/**",
                                "/api/applications",
                                "/api/applications/*",
                                "/api/monitored-apis",
                                "/api/monitored-apis/*"
                        ).permitAll()
                        // Telemetry ingestion endpoints - allow unauthenticated POST/OPTIONS for agent heartbeats & metrics
                        .requestMatchers(HttpMethod.POST, "/api/v1/metrics", "/api/v1/metrics/agent", "/api/agent/heartbeat", "/api/agent/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/api/agent/**").permitAll()
                        // Mutating operations require non-VIEWER authenticated roles
                        .requestMatchers(HttpMethod.POST,
                                "/api/resources/**",
                                "/api/universal-resources/**",
                                "/api/websites/**",
                                "/api/servers/**",
                                "/api/endpoints/**",
                                "/network-devices/**",
                                "/api/applications/**",
                                "/api/monitored-apis/**",
                                "/api/employees/**"
                        ).hasAnyRole("ADMIN", "IT_ADMIN", "IT_HEAD", "USER")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/resources/**",
                                "/api/websites/**",
                                "/api/servers/**",
                                "/api/endpoints/**",
                                "/network-devices/**",
                                "/api/applications/**",
                                "/api/monitored-apis/**",
                                "/api/common-alerts/**",
                                "/api/api-alerts/**",
                                "/api/server-alerts/**",
                                "/api/website-alerts/**",
                                "/api/endpoint-alerts/**",
                                "/api/application-alerts/**",
                                "/network-alerts/**",
                                "/api/employees/**"
                        ).hasAnyRole("ADMIN", "IT_ADMIN", "IT_HEAD", "USER")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/resources/**",
                                "/api/websites/**",
                                "/api/servers/**",
                                "/api/endpoints/**",
                                "/network-devices/**",
                                "/api/server-alerts/**",
                                "/api/employees/**"
                        ).hasAnyRole("ADMIN", "IT_ADMIN", "IT_HEAD", "USER")
                        // Account profile, settings, AI, email, employees require authentication
                        .anyRequest().authenticated()
                )
                .addFilterBefore(authTokenFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(corsAllowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
