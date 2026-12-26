# Observability stack

Two small Spring Boot services with metrics, logs, traces, SLOs and alerts, all running in Docker Compose. A switch breaks one service on purpose, so you can watch an alert fire and find the cause.

```mermaid
flowchart LR
    k6[k6 load test] --> orders
    orders -->|reserve stock| inventory
    orders --> odb[(PostgreSQL)]
    inventory --> idb[(PostgreSQL)]

    orders & inventory -->|metrics| prometheus[Prometheus]
    orders & inventory -->|logs and traces| alloy[Grafana Alloy]
    alloy -->|logs| loki[Loki]
    alloy -->|traces| tempo[Tempo]

    prometheus -->|alerts| alertmanager[Alertmanager] -->|email| mailpit[Mailpit inbox]
    prometheus & loki & tempo --> grafana[Grafana]
```

## Run it

You need Docker with about 2 GB of free memory. Copy `.env.example` to `.env` and change the passwords, then:

```
docker compose up -d --build --wait
```

| What | Where |
|---|---|
| Dashboard | http://localhost:3000, user `admin`, password from `.env` |
| Alert emails | http://localhost:8025 |
| Prometheus | http://localhost:9090 |
| Alertmanager | http://localhost:9093 |
| Orders API | `POST http://localhost:8081/api/orders` with `{"sku":"KEYBOARD","quantity":1}` |

Send traffic: 20 orders a second for a minute.

```
docker compose run --rm k6
```

Stop with `docker compose down`. Add `-v` to delete the stored data too.

## Break it

Start a longer load, then turn the fault on in a second terminal. In PowerShell 5.1, use Git Bash or put the JSON in a file.

```
docker compose run --rm -e RATE=40 -e DURATION=15m k6
curl -X PUT http://localhost:8082/admin/fault -H "Content-Type: application/json" -d '{"errorRate":0.4,"latencyMs":400}'
```

Watch the dashboard and the inbox, follow the [runbook](docs/runbook.md) to the cause, then turn the fault off:

```
curl -X DELETE http://localhost:8082/admin/fault
```

This exact run is written up in the [incident report](docs/incident-report.md).

![Dashboard during the incident](docs/images/incident.png)

## SLOs

| Promise | Target | Pages when |
|---|---|---|
| Orders do not fail (no 5xx) | 99.5% over 30 days | over 7.2% failed, in both the last hour and the last 5 minutes |
| Orders are answered within 300 ms | 95% over 30 days | over 30% were slow, in both the last hour and the last 5 minutes |

A slower, longer pair of windows (6 hours and 30 minutes) raises a ticket instead of a page.

## Design decisions

- **Page on symptoms.** Alerts watch what customers notice in `orders`. A failing `inventory` alone does not page, because it only matters if orders suffer.
- **Two windows per alert.** The long window ignores blips. The short one lets the alert clear soon after the problem ends.
- **"Sold out" is not an error.** It returns 409 and counts as good. An SLO that counted it would page for empty shelves.
- **No transaction around the HTTP call.** `orders` saves, calls `inventory`, then saves again. Holding a database connection while waiting would let a slow `inventory` use up the pool.
- **Timeouts on every call.** One second to connect, two to read. Without them a stuck `inventory` would hang `orders` as well.
- **Trace IDs are not Loki labels.** Each label value makes a new stream, so a unique ID per request would overload Loki. They are stored as structured metadata, which is still searchable.
- **k6 sends at a fixed rate.** A fixed number of users would slow down along with the service and hide the problem.
- **Alert rules have tests.** `docker compose run --rm rules-test` feeds made-up traffic to the rules in seconds.

## Tests

```
cd orders && ./mvnw test
cd inventory && ./mvnw test
docker compose run --rm rules-test
```

The service tests need Docker, because they start a real PostgreSQL. One sends 50 concurrent requests for 20 items and checks that exactly 20 succeed.

## Measured

On a Windows 11 PC with Docker limited to 10 GB and 14 CPUs. The load generator and the services share the machine, so treat these as a baseline, not a capacity figure.

| What | Result |
|---|---|
| Placing an order, 40 a second for a minute | median 19 ms, 95th percentile 29 ms, no failures in 4,657 requests |
| The same during the incident | 41% of orders failed, and the rest took over 400 ms |
| Fault to alert firing | 1 min 58 s |
| Fault to email in the inbox | 2 min 5 s |
| Fault removed to alert clearing | 3 min 37 s |
| Memory for the whole stack under load | about 1.5 GB |

## Limits

- Everything runs as a single copy on one machine with local disk. If the machine goes down, so does the monitoring.
- A timeout does not prove `inventory` did nothing. It may have reserved stock for an order recorded as `FAILED`. A real shop would need idempotent reservations or a clean-up job.
- Every trace is kept. Real traffic would need sampling.
- Prometheus misses requests made before it first scrapes a new series, so the first few seconds after a start are undercounted.
- The first requests after a start are slow, up to about 2 s, while the JVM warms up.
- With little traffic, a few failed requests can page, because the alerts look at ratios.
- Alloy reads container logs through the Docker socket, which is as powerful as root on the host. Do not copy that to a shared machine.
- The APIs have no login, and all ports are open to this computer only.
