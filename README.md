# resilient-price-feed

[![CI](https://github.com/Mojtaba98mz/resilient-price-feed/actions/workflows/ci.yml/badge.svg)](https://github.com/Mojtaba98mz/resilient-price-feed/actions/workflows/ci.yml)

A precious-metal spot price service that **stays available when its upstream providers don't**.

Java 21 · Spring Boot 3.5 · Resilience4j · Redis · Micrometer / Prometheus · WireMock · Testcontainers

> Based on a real incident pattern: an unreliable third-party price feed taking a trading platform down with it.
> In production I fixed that with Resilience4j circuit breakers, retries and provider fallback;
> this repo is a standalone version of that approach, plus a last-known-price cache.

## What can go wrong upstream, and what the service does about it

| Upstream behaviour | Mechanism | Result for the caller |
|---|---|---|
| One request fails (5xx, connection reset) | Retry with exponential backoff **and jitter** | Same provider, slightly slower |
| Provider hangs | Connect/read timeouts on the HTTP client | Bounded latency, then retry or fallback |
| Provider keeps failing | Circuit breaker per provider | Broken provider skipped in microseconds, no load added to it |
| Primary down | Ordered provider chain | Secondary provider's price |
| Every provider down | Last-known price in Redis | Price served with `"stale": true` |
| Every provider down for too long | `pricefeed.max-staleness` | `503` — an old price is worse than no price for trading |

```mermaid
flowchart LR
    C[Client] --> S[PriceService]
    S --> P1["primary<br/>timeout · retry · breaker"]
    S -. on failure .-> P2["secondary<br/>timeout · retry · breaker"]
    S -. all failed .-> R[(Redis<br/>last known price)]
    P1 --> U1[Upstream API 1]
    P2 --> U2[Upstream API 2]
```

## Design decisions

**Retry outside, circuit breaker inside.** Every attempt is recorded by the breaker, and once it opens,
`CallNotPermittedException` is excluded from retrying — a known-broken provider costs nothing.

**Only transient failures are retried.** A 4xx or an unusable body fails the same way the second time,
so retrying it only adds latency and load (`ResilienceConfig#isTransient`).

**Jitter on backoff.** Fixed retry intervals make every instance hit a recovering provider at the same instant.
Randomised exponential backoff spreads those retries out.

**Stale is explicit.** When the service falls back to the cached price, the response says so. Clients that must
not trade on old prices can refuse it; dashboards can still display it.

**One breaker and retry per provider**, built from shared settings, so a failing primary never trips the
secondary's breaker.

## Tests

The upstream providers are WireMock servers whose behaviour each test scripts; Redis is real (Testcontainers).

| Test | Proves |
|---|---|
| `retriesATransientFailureOnTheSameProvider` | A single 503 is absorbed by a retry; the fallback is not used |
| `fallsBackToTheSecondaryProviderWhenThePrimaryIsDown` | Retries are bounded, then the next provider answers |
| `slowProviderIsCutOffByTheReadTimeout` | A 2 s upstream delay costs ~600 ms, not 4 s |
| `openCircuitStopsCallingABrokenProvider` | After the breaker opens, the primary receives no more requests |
| `servesTheLastKnownPriceMarkedStaleWhenEveryProviderFails` | Total upstream outage still answers, flagged as stale |
| `refusesToServeAPriceOlderThanTheStalenessLimit` | Beyond the staleness limit the answer is 503 |

## Running it

```bash
mvn verify                 # all tests, Docker required

docker compose up -d       # Redis + two fake providers on :9001 and :9002
mvn spring-boot:run
curl localhost:8080/api/v1/prices/XAU

docker compose stop primary-provider     # watch the fallback
docker compose stop secondary-provider   # watch the stale price
curl localhost:8080/actuator/prometheus | grep resilience4j_circuitbreaker_state
```

## Observability

Circuit breaker state, failure rate and retry counts are exported per provider through Micrometer
(`resilience4j_circuitbreaker_*`, `resilience4j_retry_*` on `/actuator/prometheus`), so an open breaker
can alert before anyone notices stale prices.

---

**Mojtaba Zamandi** — Senior Java Backend Engineer · [LinkedIn](https://www.linkedin.com/in/mojtaba-zamandi)
