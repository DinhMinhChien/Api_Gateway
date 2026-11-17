package com.example.api_gateway.config;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.stream.Collectors;

@Component
public class DelegatingSecurityFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                // Lọc những Authentication hợp lệ và là dạng JWT
                .filter(auth -> auth != null && auth.isAuthenticated() && auth instanceof JwtAuthenticationToken)
                .cast(JwtAuthenticationToken.class)
                .flatMap(jwtAuth -> {

                    // 1. Lấy username (preferred_username) từ payload của Token
                    String username = jwtAuth.getToken().getClaimAsString("preferred_username");

                    // Dự phòng nếu không có preferred_username thì lấy Subject (sub)
                    if (username == null) {
                        username = jwtAuth.getToken().getSubject();
                    }
                    // 2. Lấy UUID để đổi mật khẩu hoặc thao tác với Keycloak Admin
                    String keycloakUserId = jwtAuth.getToken().getClaimAsString("sub");

                    // 3. Lấy ra chuỗi các Role (Đã được xử lý ở class SecurityConfig của bạn)
                    String roles = jwtAuth.getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority)
                            .collect(Collectors.joining(","));

                    // 4. Tiến hành clone request cũ, chèn thêm 3 header mới
                    ServerHttpRequest modifiedRequest = exchange.getRequest().mutate()
                            .header("X-User-Name", username)
                            .header("X-Keycloak-User-Id", keycloakUserId)
                            .header("X-User-Roles", roles)
                            .build();

                    // 4. Tạo ra một exchange mới chứa cái request vừa sửa
                    ServerWebExchange modifiedExchange = exchange.mutate()
                            .request(modifiedRequest)
                            .build();

                    // 5. Chuyển tiếp đi
                    return chain.filter(modifiedExchange);
                })
                // Nếu không có Token (Ví dụ các đường dẫn /v1/auth/** được permitAll), thì chuyển tiếp luôn request gốc
                .switchIfEmpty(chain.filter(exchange));
    }

    @Override
    public int getOrder() {
        // Đặt số càng nhỏ thì Filter chạy càng sớm,
        // ở đây đặt 0 hoặc thấp hơn để đảm bảo nó chạy sau khi Security đã xác thực xong.
        return 0;
    }
}