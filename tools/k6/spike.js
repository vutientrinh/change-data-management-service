import http from 'k6/http';
import crypto from 'k6/crypto';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.CDMS_URL || 'http://localhost:8080';
const SECRET = __ENV.CDMS_WEBHOOK_SECRET || 'local-dev-secret';
const DUPLICATE_RATE = Number(__ENV.DUPLICATE_RATE || 0.1);
const ID_FROM = Number(__ENV.PRODUCT_ID_FROM || 2000001);
const ID_RANGE = Number(__ENV.PRODUCT_ID_RANGE || 2000);

const processed = new Counter('webhook_processed');
const duplicates = new Counter('webhook_duplicates');

export const options = {
  scenarios: {
    spike: {
      executor: 'ramping-vus',
      startVUs: 5,
      stages: [
        { duration: '20s', target: 5 },
        { duration: '10s', target: 200 },
        { duration: '30s', target: 200 },
        { duration: '10s', target: 5 },
        { duration: '20s', target: 5 },
      ],
    },
  },
  thresholds: {
    'http_req_failed': ['rate<0.01'],
    'http_req_duration': ['p(95)<2000'],
  },
};

let lastEvent = null;

function product(id) {
  return {
    productId: id,
    sku: `K6-SKU-${id}`,
    partnerSKU: `K6-P-${id}`,
    productName: `Spike product ${id}`,
    assetType: 'Single',
    hasSerial: false,
    hasExpiration: false,
    color: ['Red', 'Blue', 'Green', 'Black', 'White'][Math.floor(Math.random() * 5)],
    size: 'M',
    description: 'k6 spike test',
    isActive: true,
    units: ['PCS'],
    categories: [{ categoryCode: 'HOME', categoryName: 'Home & Living' }],
  };
}

function newEvent() {
  const products = [];
  const ids = new Set();
  while (ids.size < 5) {
    ids.add(ID_FROM + Math.floor(Math.random() * ID_RANGE));
  }
  ids.forEach((id) => products.push(product(id)));
  return {
    id: `k6-${__VU}-${__ITER}-${Date.now()}`,
    body: JSON.stringify({ occurredAt: new Date().toISOString(), products }),
  };
}

export default function () {
  const redeliver = lastEvent !== null && Math.random() < DUPLICATE_RATE;
  const event = redeliver ? lastEvent : newEvent();
  lastEvent = event;

  const res = http.post(`${BASE_URL}/api/v1/webhooks/products`, event.body, {
    headers: {
      'Content-Type': 'application/json',
      'X-Event-Id': event.id,
      'X-Signature': `sha256=${crypto.hmac('sha256', SECRET, event.body, 'hex')}`,
    },
  });

  const ok = check(res, { 'status is 200': (r) => r.status === 200 });
  if (ok) {
    if (res.json('duplicate')) {
      duplicates.add(1);
    } else {
      processed.add(1);
    }
  }
}
