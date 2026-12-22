package com.example.api_gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeExchange(exchanges -> exchanges

                        // ===== 0. API nội bộ: chặn tuyệt đối =====
                        .pathMatchers("/v1/internal/**").denyAll()

                        // ===== 1. Preflight CORS không có token =====
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()

                        .pathMatchers(HttpMethod.POST, "/v1/auth/logout").authenticated()

                        // ===== 2. Công khai: khu vực không cần token =====
                        .pathMatchers("/v1/auth/**").permitAll()

                        .pathMatchers("/v1/public/**").permitAll()

                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    private ReactiveJwtAuthenticationConverter jwtAuthenticationConverter() {
        ReactiveJwtAuthenticationConverter converter = new ReactiveJwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();

            Map<String, Object> resourceAccess = jwt.getClaim("resource_access");
            if (resourceAccess != null) {
                Map<String, Object> backend = (Map<String, Object>) resourceAccess.get("auth-user");
                if (backend != null) {
                    List<String> roles = (List<String>) backend.get("roles");
                    if (roles != null) {
                        roles.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
                    }
                }
            }

            // Đổi List thành Flux để phù hợp với WebFlux (Reactive)
            return Flux.fromIterable(authorities);
        });

        return converter;
    }
}