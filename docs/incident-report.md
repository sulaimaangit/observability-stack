# Incident report: orders failing and slow

**Date:** 26 December 2026. Times are UTC; the dashboard images show India time, 5 h 30 min later.
**Type:** planned exercise. The fault was injected on purpose, under a steady load of 40 orders a second.

## Summary

For 4 minutes 50 seconds, `inventory` answered every request 400 ms late and failed about 4 in 10 of them. Of the 11,624 orders placed in that time, **4,742 (41%) failed**. The rest took over 400 ms; before the fault, 95% of requests finished within 52 ms. The on-call page arrived 2 minutes 5 seconds after the fault began. Removing the fault fixed it at once.

![Dashboard during the incident](images/incident.png)

## Timeline

| Time | After fault | Event |
|---|---|---|
| 14:25:44 | 0:00 | Fault switched on in `inventory`: 40% errors, 400 ms delay |
| 14:27:42 | 1:58 | `OrdersFailing` fires |
| 14:27:49 | 2:05 | Page email arrives |
| 14:30:01 | 4:17 | `OrdersSlow` fires |
| 14:30:34 | 4:50 | Fault switched off; the last failed order is in the same second |
| 14:31:40 | 5:56 | `OrdersSlow` clears |
| 14:32:19 | 6:35 | Ticket email arrives for slowness that is already fixed |
| 14:34:11 | 8:27 | `OrdersFailing` clears |
| 14:34:49 | 9:05 | "Resolved" email arrives |

## How the cause was found

1. **Which service?** The error-rate chart showed both services failing, `inventory` (39%) more than `orders` (25%). That pointed at `inventory`.
2. **Is it load?** No. Request threads stayed near 10% and database connections were mostly idle.
3. **What does one failure look like?** In a failed trace, `orders` took 431 ms, and 402 ms of that was inside `inventory`, which returned a 500.
4. **Why?** The logs for that trace had `Injected delay latencyMs=400` and `Injected failure` from `inventory`.
5. **What changed?** The `inventory` log had `Fault switch changed errorRate=0.4 latencyMs=400` at 14:25:44, the second the errors began.

## Cause

The fault switch. In a real system, the same picture would come from a bad release or a struggling dependency behind `inventory`.

`orders` made it no worse: it kept answering, held no database connections while waiting, and recorded every failed order. The 4,742 failures counted by the load test match the 4,742 `FAILED` rows in its database.

## What went well

- The page described what customers saw, not a guess about the cause.
- One trace ID led from the chart to the exact log line.
- Nothing had to be restarted.

## What did not go well

- **The latency page was slow.** It took over 4 minutes because quick order lookups count in the same SLO as placing an order, and hid how slow placing one had become.
- **Tickets arrived after the fix.** Ticket alerts are held back only while a page is firing, so they were sent once the pages cleared. The availability ticket was still open five minutes after the "resolved" email.

## Follow-up

| Action | Status |
|---|---|
| Measure placing an order separately from looking one up | Open |
| Stop tickets being sent just after a page for the same problem | Open |
| Retry a failed reservation once, after making reservations safe to repeat | Open |
| Make the trace-to-logs link work for trace IDs that start with zero (found while investigating) | Done |
