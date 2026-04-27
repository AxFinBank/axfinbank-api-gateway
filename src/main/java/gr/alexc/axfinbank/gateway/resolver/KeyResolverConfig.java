package gr.alexc.axfinbank.gateway.resolver;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

/**
 * Redis rate-limiter key resolvers. Primary key is {@code X-Customer-Id}; we fall back to the
 * remote IP for unauthenticated flows (e.g. {@code /auth/**}).
 */
@Configuration
public class KeyResolverConfig {

    @Bean
    @Primary
    public KeyResolver customerIdKeyResolver() {
        return exchange -> {
            String customerId = exchange.getRequest().getHeaders().getFirst("X-Customer-Id");
            if (customerId != null && !customerId.isBlank()) {
                return Mono.just(customerId);
            }
            InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
            String ip = remote != null && remote.getAddress() != null
                    ? remote.getAddress().getHostAddress()
                    : "anonymous";
            return Mono.just(ip);
        };
    }

    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
            String ip = remote != null && remote.getAddress() != null
                    ? remote.getAddress().getHostAddress()
                    : "anonymous";
            return Mono.just(ip);
        };
    }
}
