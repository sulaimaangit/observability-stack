// Steady order traffic. Run with: docker compose run --rm k6
// Change it with: docker compose run --rm -e RATE=50 -e DURATION=5m k6
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.ORDERS_URL || 'http://orders:8081';
const IN_STOCK = ['KEYBOARD', 'MOUSE', 'MONITOR'];

export const options = {
  scenarios: {
    orders: {
      // Fixed arrival rate: k6 keeps sending at the same pace when the service slows
      // down, as real users would. A fixed number of users would send less and hide it.
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.RATE || 20),
      timeUnit: '1s',
      duration: __ENV.DURATION || '1m',
      preAllocatedVUs: 50,
      maxVUs: 300,
    },
  },
  thresholds: {
    'checks': ['rate>0.995'],
    'http_req_duration{name:place order}': ['p(95)<300'],
  },
};

export default function () {
  // About 1 order in 20 is for a sold-out item, to show that a 409 is not an error.
  const soldOut = Math.random() < 0.05;
  const sku = soldOut ? 'SOLD-OUT' : IN_STOCK[Math.floor(Math.random() * IN_STOCK.length)];

  const placed = http.post(`${BASE}/api/orders`, JSON.stringify({ sku, quantity: 1 }), {
    headers: { 'Content-Type': 'application/json' },
    responseCallback: http.expectedStatuses(201, 409),
    tags: { name: 'place order' },
  });
  check(placed, { 'order answered': (r) => r.status === (soldOut ? 409 : 201) });

  if (placed.status === 201) {
    const found = http.get(`${BASE}/api/orders/${placed.json('id')}`, { tags: { name: 'read order' } });
    check(found, { 'order readable': (r) => r.status === 200 });
  }
}
