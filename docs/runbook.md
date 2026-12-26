# Runbook

Start every alert at the [Services overview](http://localhost:3000/d/services) dashboard.

## OrdersFailing

Customers cannot place orders. Fires when over 7.2% of order requests failed in both the last hour and the last 5 minutes.

1. **Which service?** Look at *Error rate (5xx)*. If `inventory` is failing too, the cause is probably there. If only `orders` is, look at `orders` and at *Orders waiting on inventory*.
2. **Is it load?** Look at *Saturation*. Busy threads or database connections near 100% mean the service is overloaded or stuck on something slow.
3. **What does one failure look like?** In Explore, choose Tempo and run:
   `{resource.service.name="orders" && span.status="503"}`
   Open a trace. The deepest failing span is where the problem starts.
4. **Why?** Use "Logs for this span" on that span, or read the *Warnings and errors* panel.
5. **What changed?** Compare the start time with recent deployments and configuration changes. In this demo, check the fault switch: `curl.exe http://localhost:8082/admin/fault`

Fix it by undoing the change that caused it. If `inventory` is down, `orders` recovers by itself once `inventory` is back.

## OrdersSlow

Orders work but are slow. Fires when over 30% of answered requests took more than 300 ms in both the last hour and the last 5 minutes.

1. Compare *95th percentile by service* with *Orders waiting on inventory*. If they rise together, the time is spent in `inventory`.
2. Click a point on the latency chart to open an example trace, and find the longest span with no slow child.
3. Check *Database connections in use* and *Heap used* for that service.

## ServiceDown

Prometheus could not reach a service for 30 seconds.

1. `docker compose ps` shows whether it is stopped, restarting or unhealthy.
2. `docker compose logs --tail 50 <service>` shows why.
3. `docker compose up -d <service>` starts it again.

While `inventory` is down, `orders` answers 503 and records each order as `FAILED`.
