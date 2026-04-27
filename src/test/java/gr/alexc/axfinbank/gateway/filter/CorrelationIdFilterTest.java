package gr.alexc.axfinbank.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void generatesCorrelationIdWhenAbsent() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/accounts/1"));

        AtomicReference<String> propagated = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            propagated.set(ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(propagated.get()).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.HEADER))
                .isEqualTo(propagated.get());
    }

    @Test
    void reusesCorrelationIdWhenProvided() {
        String incoming = "abc-123";
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/accounts/1")
                        .header(CorrelationIdFilter.HEADER, incoming));

        AtomicReference<String> propagated = new AtomicReference<>();
        GatewayFilterChain chain = (ServerWebExchange ex) -> {
            propagated.set(ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(propagated.get()).isEqualTo(incoming);
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.HEADER))
                .isEqualTo(incoming);
    }

    @Test
    void runsBeforeJwtFilter() {
        assertThat(filter.getOrder()).isLessThan(JwtAuthFilter.ORDER);
    }
}
