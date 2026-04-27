package gr.alexc.axfinbank.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotencyKeyGatewayFilterFactoryTest {

    private final IdempotencyKeyGatewayFilterFactory factory = new IdempotencyKeyGatewayFilterFactory();
    private final GatewayFilter filter = factory.apply(new IdempotencyKeyGatewayFilterFactory.Config());

    @Test
    void allowsGetWithoutHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/transactions/42"));

        AtomicBoolean continued = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            continued.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(continued).isTrue();
    }

    @Test
    void rejectsPostWithoutHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/transactions"));

        AtomicBoolean continued = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            continued.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(continued).isFalse();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void allowsPostWithHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/transactions")
                        .header("Idempotency-Key", "key-abc"));

        AtomicBoolean continued = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            continued.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(continued).isTrue();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void rejectsPostWithBlankHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/transactions")
                        .header("Idempotency-Key", "   "));

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
