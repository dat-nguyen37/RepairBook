package com.repairbook.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;
    private final List<String> allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            ObjectMapper objectMapper,
            @Value("${app.security.allowed-origins:http://localhost:5173}") String allowedOriginsCsv
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.objectMapper = objectMapper;
        this.allowedOrigins = Arrays.stream(allowedOriginsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((req, res, ex) -> writeProblem(
                                res,
                                HttpStatus.UNAUTHORIZED,
                                "UNAUTHORIZED",
                                "Chưa xác thực",
                                "Bạn cần đăng nhập để truy cập chức năng này."
                        ))
                        .accessDeniedHandler((req, res, ex) -> writeProblem(
                                res,
                                HttpStatus.FORBIDDEN,
                                "ACCESS_DENIED",
                                "Không có quyền truy cập",
                                "Bạn không có quyền thực hiện thao tác này."
                        ))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/users/by-employee/*").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers("/api/v1/users/*/reset-password").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers("/api/v1/users/**").hasRole("OWNER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/employees").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/employees").hasRole("OWNER")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/employees/*").hasRole("OWNER")
                        .requestMatchers("/api/v1/employees/*/pay-rates").hasRole("OWNER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/employees/*").authenticated()
                        .requestMatchers("/api/v1/customers/**").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/tickets").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/tickets/*").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/tickets/*/assignments").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers("/api/v1/tickets/*/payments/**").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/tickets/*/receipt.pdf").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers("/api/v1/tickets/**").authenticated()
                        .requestMatchers("/api/v1/attendance/check-in", "/api/v1/attendance/check-out", "/api/v1/attendance/me", "/api/v1/attendance/requests").authenticated()
                        .requestMatchers("/api/v1/attendance/**").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/overtime").authenticated()
                        .requestMatchers("/api/v1/overtime/**").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/expense-claims/*/approve", "/api/v1/expense-claims/*/reject").hasAnyRole("OWNER", "MANAGER")
                        .requestMatchers("/api/v1/expense-claims/**").authenticated()
                        .requestMatchers("/api/v1/payroll/me/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/payroll/periods/*/payslips/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/payroll/periods", "/api/v1/payroll/periods/*/lock", "/api/v1/payroll/periods/*/unlock", "/api/v1/payroll/periods/*/pay").hasRole("OWNER")
                        .requestMatchers("/api/v1/payroll/**").hasAnyRole("OWNER", "MANAGER")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private void writeProblem(
            HttpServletResponse response,
            HttpStatus status,
            String code,
            String title,
            String detail
    ) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://repairbook.local/errors/" + code.toLowerCase().replace('_', '-')));
        problem.setTitle(title);
        problem.setProperty("code", code);

        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
