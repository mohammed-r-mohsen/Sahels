import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const tenantLeakCount = new Counter('h1_tenant_leaks');
const tenantIsolationPass = new Rate('h1_isolation_pass_rate');

export const options = {
  stages: [
    { duration: '20s', target: 10 }, // steady baseline
    { duration: '30s', target: 25 }, // morning peak burst
    { duration: '10s', target: 0 },  // ramp-down
  ],
  thresholds: {
    http_req_duration: ['p(95)<2500'], // H2 target: P95 <= 2.5s
    http_req_failed: ['rate<0.05'],
    h1_tenant_leaks: ['count==0'],     // H1 target: 0% cross-tenant leak
  },
};

const BASE = __ENV.BASE_URL || 'http://localhost:8080';

export function setup() {
  const login1 = http.post(`${BASE}/api/auth/login`, JSON.stringify({
    username: 'clinic1', password: '1234', clinicId: 1
  }), { headers: { 'Content-Type': 'application/json' } });

  const login2 = http.post(`${BASE}/api/auth/login`, JSON.stringify({
    username: 'clinic2', password: '1234', clinicId: 2
  }), { headers: { 'Content-Type': 'application/json' } });

  return {
    token1: login1.json('token'),
    token2: login2.json('token'),
  };
}

export default function (data) {
  const h1 = { 'Content-Type': 'application/json', 'Authorization': `Bearer ${data.token1}` };
  const h2 = { 'Content-Type': 'application/json', 'Authorization': `Bearer ${data.token2}` };

  // 1. Read Clinic 1 appointments (DB + RLS + Service)
  const r1 = http.get(`${BASE}/api/appointments`, { headers: h1 });
  check(r1, { 'appointments status 200': (r) => r.status === 200 });

  // 2. H1 Cross-tenant probe: Clinic 2 tries to access Clinic 1 doctors/records
  const rLeak = http.get(`${BASE}/api/clinics/1/doctors`, { headers: h2 });
  const isolated = rLeak.status === 403 || rLeak.status === 401;
  tenantIsolationPass.add(isolated);
  if (!isolated) tenantLeakCount.add(1);
  check(rLeak, { 'H1 cross-tenant blocked (403)': () => isolated });

  // 3. PDPL Guardrail check
  const rGuard = http.post(`${BASE}/api/guardrail/check`, JSON.stringify({
    text: 'احجز موعد ورقمي 0501234567'
  }), { headers: h1 });
  check(rGuard, { 'guardrail allowed 200': (r) => r.status === 200 });

  sleep(0.5);
}

export function handleSummary(data) {
  return {
    'benchmark-results.json': JSON.stringify(data, null, 2),
  };
}
