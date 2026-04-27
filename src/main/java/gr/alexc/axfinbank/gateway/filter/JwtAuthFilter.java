package gr.alexc.axfinbank.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Global filter that validates the incoming bearer JWT and injects trusted {@code X-*} headers
 * for downstream services. Public paths ({@code /auth/**}, {@code /actuator/health}) are skipped.
 *
 * <p>Downstream services MUST NOT re-validate the JWT — they trust these injected headers.
 */
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    public static final int ORDER = -100;

    private static final List<String> PUBLIC_PREFIXES = List.of("/auth/", "/actuator/health");

    private final ReactiveJwtDecoder jwtDecoder;

    public JwtAuthFilter(ReactiveJwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (isPublic(path)) {
            return chain.filter(exchange);
        }

        String token = extractBearer(exchange.getRequest());
        if (token == null) {
            return unauthorized(exchange);
        }

        return jwtDecoder.decode(token)
                .flatMap(jwt -> chain.filter(exchange.mutate().request(enrich(exchange, jwt)).build()))
                .onErrorResume(JwtException.class, e -> unauthorized(exchange));
    }

    private ServerHttpRequest enrich(ServerWebExchange exchange, Jwt jwt) {
        String customerId = jwt.getClaimAsString("sub");
        String tenant = jwt.getClaimAsString("tenant");
        String roles = rolesHeader(jwt);
        String correlationId = exchange.getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER);

        ServerHttpRequest.Builder builder = exchange.getRequest().mutate();
        if (customerId != null) builder.header("X-Customer-Id", customerId);
        if (roles != null && !roles.isBlank()) builder.header("X-Account-Roles", roles);
        if (tenant != null) builder.header("X-Tenant-Id", tenant);
        if (correlationId != null) builder.header(CorrelationIdFilter.HEADER, correlationId);
        return builder.build();
    }

    @SuppressWarnings("unchecked")
    private String rolesHeader(Jwt jwt) {
        Object raw = jwt.getClaim("roles");
        if (raw instanceof Collection<?> c) {
            return c.stream().map(String::valueOf).collect(Collectors.joining(","));
        }
        if (raw instanceof String s) {
            return s;
        }
        return null;
    }

    private static String extractBearer(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst("Authorization");
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        String token = header.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private static boolean isPublic(String path) {
        for (String prefix : PUBLIC_PREFIXES) {
            if (path.startsWith(prefix)) return true;
        }
        return false;
    }

    private static Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}
