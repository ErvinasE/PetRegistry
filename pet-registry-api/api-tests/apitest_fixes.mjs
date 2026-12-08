// Tests of the requirement fixes (branch fix-requirements). Needs a fresh database (the demo data of
// docs/schema.sql), like the other two scripts. Run:  node apitest_fixes.mjs
import { call, check, expect, loginAll, finish, future } from './lib.mjs';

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

// ================================================================== requirement 7: caretakers assigned to a service
// Demo data: Tomas (4) is assigned to service 2 (grooming); service 3 has nobody (= every caretaker of company 1).
console.log('--- caretakers assigned to a service');
await expect('service 2 lists Tomas as assigned', call('GET', '/api/services/2', T.rasa), 200,
  j => JSON.stringify(j.caretakerIds) === '[4]');
await expect('service 3 has nobody assigned', call('GET', '/api/services/3', T.rasa), 200,
  j => Array.isArray(j.caretakerIds) && j.caretakerIds.length === 0);
await expect('Lukas joins company 1', call('PUT', '/api/companies/1/caretakers/6', T.admin), 200);
await expect('service 2 offers only Tomas', call('GET', '/api/services/2/caretakers', T.anna), 200,
  j => j.length === 1 && j[0].id === 4);
await expect('service 3 offers both', call('GET', '/api/services/3/caretakers', T.anna), 200,
  j => j.map(c => c.id).sort().join() === '4,6');

const day = future(15);
const book = { petId: 1, serviceId: 2, caretakerId: 6, start: day };
r = await expect('booking service 2 with Lukas refused', call('POST', '/api/reservations', T.anna, book), 400,
  j => JSON.stringify(j).includes('nepriskirtas'));
r = await expect('Lukas has no free times for service 2', call('GET', `/api/services/2/availability?date=${day.slice(0, 10)}&caretakerId=6`, T.anna), 200,
  j => j.length === 0);

const s1 = (await call('GET', '/api/services/2', T.rasa)).json;
const body = { title: s1.title, description: s1.description, type: s1.type, price: s1.price,
  durationMinutes: s1.durationMinutes, location: s1.location, allowedSpecies: s1.allowedSpecies, allowedSizes: s1.allowedSizes };
await expect('rasa assigns Tomas and Lukas', call('PUT', '/api/services/2', T.rasa, { ...body, caretakerIds: [4, 6] }), 200,
  j => JSON.stringify(j.caretakerIds) === '[4,6]');
await expect('Lukas now has free times', call('GET', `/api/services/2/availability?date=${day.slice(0, 10)}&caretakerId=6`, T.anna), 200,
  j => j.length > 0);
r = await expect('booking with Lukas now works', call('POST', '/api/reservations', T.anna, book), 201, j => j.caretakerId === 6);
await expect('Eglė (other company) refused', call('PUT', '/api/services/2', T.rasa, { ...body, caretakerIds: [5] }), 400,
  j => JSON.stringify(j).includes('caretakerIds'));
await expect('an owner id is not a caretaker', call('PUT', '/api/services/2', T.rasa, { ...body, caretakerIds: [7] }), 400);
await expect('no caretakerIds = keep them', call('PUT', '/api/services/2', T.rasa, body), 200,
  j => JSON.stringify(j.caretakerIds) === '[4,6]');
await expect('Lukas leaves company 1', call('DELETE', '/api/companies/1/caretakers/6', T.rasa), 200);
await expect('and is no longer assigned', call('GET', '/api/services/2', T.rasa), 200,
  j => JSON.stringify(j.caretakerIds) === '[4]');
r = await expect('new service with an assigned caretaker', call('POST', '/api/services', T.rasa, { ...body, title: 'Trumpas pasivaikščiojimas', caretakerIds: [4] }), 201,
  j => JSON.stringify(j.caretakerIds) === '[4]');
await expect('empty list = everybody again', call('PUT', `/api/services/${r.json.id}`, T.rasa, { ...body, caretakerIds: [] }), 200,
  j => j.caretakerIds.length === 0);
await expect('service with assignments can be deleted', call('DELETE', `/api/services/${r.json.id}`, T.rasa), 204);


// ================================================================== requirement 3: reviews about a pet owner are private
// Demo data: review 1 = Anna about caretaker Eglė (public). Review 2 = Eglė about the owner Anna (7).
console.log('--- reviews about pet owners');
await expect('jonas does not get the review about Anna', call('GET', '/api/reviews?targetUserId=7', T.jonas), 200, j => j.length === 0);
await expect('not in the full list either', call('GET', '/api/reviews', T.jonas), 200, j => !j.some(x => x.id === 2) && j.some(x => x.id === 1));
await expect('not by id', call('GET', '/api/reviews/2', T.jonas), 404);
await expect('Anna sees the review about herself', call('GET', '/api/reviews/2', T.anna), 200);
await expect('Eglė sees her own review', call('GET', '/api/reviews?targetUserId=7', T.egle), 200, j => j.length === 1);
await expect('a manager sees it (he decides whether to serve the owner)', call('GET', '/api/reviews/2', T.rasa), 200);
await expect('reviews about caretakers stay public', call('GET', '/api/reviews/1', T.jonas), 200);

// ================================================================== requirement 3: a blocked owner gets no new reservations
console.log('--- blocked owner');
await expect('block greta', call('PATCH', '/api/users/9/blocked?value=true', T.admin), 200);
await expect('admin cannot book for a blocked owner', call('POST', '/api/reservations', T.admin,
  { ownerId: 9, petId: 5, serviceId: 3, start: future(10) }), 400, j => j.fields.ownerId);
await expect('unblock greta', call('PATCH', '/api/users/9/blocked?value=false', T.admin), 200);

// ================================================================== the same company rating in search and in the profile
console.log('--- company rating');
r = await expect('company 2 profile', call('GET', '/api/companies/2', T.anna), 200, j => j.averageRating === 0 && j.providerRating === 5);
await expect('search shows the same number', call('GET', '/api/services', T.anna), 200,
  j => j.filter(s => s.companyId === 2).every(s => s.companyRating === r.json.providerRating));

finish();
