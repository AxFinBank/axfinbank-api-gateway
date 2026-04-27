package gr.alexc.axfinbank.gateway.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Fallback responses returned when a downstream circuit breaker is open.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @GetMapping("/transactions")
    public ResponseEntity<Map<String, String>> transactions() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error", "transactions-service-unavailable",
                        "message", "Transaction engine is temporarily unavailable. Retry shortly."));
    }

    @GetMapping("/accounts")
    public ResponseEntity<Map<String, String>> accounts() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error", "accounts-service-unavailable",
                        "message", "Account service is temporarily unavailable."));
    }

    @GetMapping("/ledger")
    public ResponseEntity<Map<String, String>> ledger() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error", "ledger-service-unavailable",
                        "message", "Ledger service is temporarily unavailable."));
    }
}
