// Tests of the requirement fixes (branch fix-requirements). Needs a fresh database (the demo data of
// docs/schema.sql), like the other two scripts. Run:  node apitest_fixes.mjs
import { call, check, expect, loginAll, finish } from './lib.mjs';

const T = await loginAll();
let r;

// ================================================================== requirement 7: reservation history of a service
console.log('--- service reservation history');
r = await expect('history of service 1 (rasa, her company)', call('GET', '/api/services/1/reservations', T.rasa), 200,
  j => Array.isArray(j) && j.length >= 1 && j.every(x => x.serviceId === 1));
check('history is newest first', r.json.every((x, i, a) => i === 0 || a[i - 1].start >= x.start), r.json);
r = await expect('history of service 3 has the CANCELLED one', call('GET', '/api/services/3/reservations', T.rasa), 200,
  j => j.some(x => x.status === 'CANCELLED'));
await expect('rasa: other company service', call('GET', '/api/services/4/reservations', T.rasa), 403);
await expect('admin: any service', call('GET', '/api/services/4/reservations', T.admin), 200, j => j.length === 1);
await expect('owner may not', call('GET', '/api/services/1/reservations', T.anna), 403);
await expect('caretaker may not', call('GET', '/api/services/1/reservations', T.tomas), 403);
await expect('unknown service', call('GET', '/api/services/999/reservations', T.admin), 404);

finish();
