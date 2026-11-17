package com.example.api_gateway.config;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtBlacklistFilter implements GlobalFilter, Ordered {

    private final ReactiveStringRedisTemplate redisTemplate;

    public JwtBlacklistFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);

            // Khớp với key prefix "BLACKLIST:" mà ta quy định ở User Service
            String redisKey = "BLACKLIST:" + token;

            return redisTemplate.hasKey(redisKey)
                    .flatMap(isBlacklisted -> {
                        if (Boolean.TRUE.equals(isBlacklisted)) {
                            // Nếu token nằm trong blacklist, trả về lỗi 401 ngay lập tức
                            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                            return exchange.getResponse().setComplete();
                        }
                        // Nếu không bị khóa, cho phép request đi tiếp
                        return chain.filter(exchange);
                    });
        }

        // Nếu không có token, bỏ qua bước check Redis (SecurityConfig sẽ chặn nếu endpoint yêu cầu xác thực)
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        // Chạy trước DelegatingSecurityFilter (order 0)
        return -1;
    }
}