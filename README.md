# axfinbank-api-gateway

Single external entry point for AxFinBank. Built on Spring Cloud Gateway (reactive) +
Resilience4j + Redis rate limiting + Keycloak JWT validation. Contains no business logic.

See `docs/api-gateway.md` for the full design.

## Responsibilities

1. TLS termination (external only)
2. JWT validation via Keycloak (JWKS)
3. Claim → header enrichment (`X-Customer-Id`, `X-Account-Roles`, `X-Tenant-Id`, `X-Correlation-Id`)
4. Redis-backed token-bucket rate limiting, keyed by customer ID
5. `Idempotency-Key` enforcement on mutating transaction routes
6. Circuit breaking / timeouts per downstream service
7. Path-based routing to internal services

## Routes

| External path             | Downstream                 | Auth          |
|---------------------------|----------------------------|---------------|
| `/api/v1/accounts/**`     | `axfinbank-cbs-accounts`       | JWT customer  |
| `/api/v1/transactions/**` | `axfinbank-cbs-transactions`   | JWT customer  |
| `/api/v1/ledger/**`       | `axfinbank-cbs-ledger`         | JWT ops/admin |
| `/auth/**`                | Keycloak                   | public        |
| `/actuator/health`        | gateway                    | public        |

## Run

```bash
mvn -B test
mvn spring-boot:run
```

Environment variables:

| Var | Default |
|-----|---------|
| `AXFINBANK_GATEWAY_PORT` | `8080` |
| `AXFINBANK_REDIS_HOST` | `localhost` |
| `AXFINBANK_KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/axfinbank` |
| `AXFINBANK_CBS_ACCOUNTS_URI` | `http://axfinbank-cbs-accounts:8082` |
| `AXFINBANK_CBS_TRANSACTIONS_URI` | `http://axfinbank-cbs-transactions:8083` |
| `AXFINBANK_CBS_LEDGER_URI` | `http://axfinbank-cbs-ledger:8081` |

## Docker

```bash
docker build -t axfinbank/api-gateway:0.1.0 .
```
