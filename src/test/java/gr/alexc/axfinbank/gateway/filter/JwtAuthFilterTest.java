package gr.alexc.axfinbank.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthFilterTest {

    private final ReactiveJwtDecoder jwtDecoder = mock(ReactiveJwtDecoder.class);
    private final JwtAuthFilter filter = new JwtAuthFilter(jwtDecoder);

    @Test
    void skipsAuthForPublicPaths() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/auth/realms/axfinbank/protocol/openid-connect/token"));

        AtomicReference<Boolean> reached = new AtomicReference<>(false);
        GatewayFilterChain chain = ex -> {
            reached.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(reached.get()).isTrue();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void rejectsMissingBearerToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/accounts/1"));

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void rejectsInvalidJwt() {
        when(jwtDecoder.decode(eq("bad")))
                .thenReturn(Mono.error(new JwtException("invalid")));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/accounts/1")
                        .header("Authorization", "Bearer bad"));

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void injectsClaimHeadersOnValidJwt() {
        Jwt jwt = Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .subject("customer-42")
                .claim("tenant", "tenant-a")
                .claim("roles", List.of("CUSTOMER", "OPS"))
                .build();
        when(jwtDecoder.decode(eq("tok"))).thenReturn(Mono.just(jwt));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/accounts/1")
                        .header("Authorization", "Bearer tok")
                        .header(CorrelationIdFilter.HEADER, "corr-1"));

        AtomicReference<String> customerId = new AtomicReference<>();
        AtomicReference<String> roles = new AtomicReference<>();
        AtomicReference<String> tenant = new AtomicReference<>();
        AtomicReference<String> corr = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            customerId.set(ex.getRequest().getHeaders().getFirst("X-Customer-Id"));
            roles.set(ex.getRequest().getHeaders().getFirst("X-Account-Roles"));
            tenant.set(ex.getRequest().getHeaders().getFirst("X-Tenant-Id"));
            corr.set(ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(customerId.get()).isEqualTo("customer-42");
        assertThat(roles.get()).isEqualTo("CUSTOMER,OPS");
        assertThat(tenant.get()).isEqualTo("tenant-a");
        assertThat(corr.get()).isEqualTo("corr-1");
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void filterOrderIsMinusOneHundred() {
        assertThat(filter.getOrder()).isEqualTo(-100);
    }
}
