import http from 'k6/http';
import { check, sleep } from 'k6';
import webhook from './spike.js';

const BASE_URL = __ENV.CDMS_URL || 'http://localhost:8080';

export const options = {
  scenarios: {
    webhooks: {
      executor: 'constant-vus',
      exec: 'webhooks',
      vus: 50,
      duration: '60s',
    },
    pullTriggers: {
      executor: 'constant-vus',
      exec: 'pullTriggers',
      vus: 2,
      duration: '60s',
    },
  },
  thresholds: {
    'http_req_failed{scenario:webhooks}': ['rate<0.01'],
  },
};

export function webhooks() {
  webhook();
}

export function pullTriggers() {
  const res = http.post(`${BASE_URL}/api/v1/pull/trigger`);
  check(res, { 'pull ran or was already running': (r) => r.status === 200 || r.status === 409 });
  sleep(2);
}
