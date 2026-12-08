// Tests of the new REST features: calendar (R3), search (R2), messages (R4), service report + photos (R5),
// public comments (R6). Needs a fresh database (the demo data of docs/schema.sql). Run:  node apitest_new.mjs
import { call, upload, download, check, expect, loginAll, future, workDay, nextSaturday, nextMonday, finish, JPEG, PNG } from './lib.mjs';

const T = await loginAll();
let r;
const hhmm = slot => slot.start.slice(11, 16);

// ================================================================== R3  calendar
console.log('--- calendar: free times');
const D = workDay(5);            // a working day; caretaker 4 (Tomas) works 09:00-18:00, lunch 13:00-14:00, max 2 animals
r = await expect('availability (owner)', call('GET', `/api/services/1/availability?date=${D}`, T.anna), 200, j => Array.isArray(j) && j.length > 0);
let times = r.json.map(hhmm);
check('slots start at 09:00', times[0] === '09:00', times);
check('12:00 free (ends exactly at the break)', times.includes('12:00'), times);
check('12:30 not free (overlaps the break)', !times.includes('12:30'), times);
check('13:00 not free (break)', !times.includes('13:00'), times);
check('14:00 free again', times.includes('14:00'), times);
check('17:00 free (ends at 18:00)', times.includes('17:00'), times);
check('17:30 not free (ends after work)', !times.includes('17:30'), times);
check('slot has caretakerIds + end', r.json[0].caretakerIds.join() === '4' && r.json[0].end.slice(11, 16) === '10:00', r.json[0]);
await expect('availability: only one caretaker', call('GET', `/api/services/1/availability?date=${D}&caretakerId=4`, T.anna), 200, j => j.length === r.json.length);
await expect('availability: other caretaker of another company has none here', call('GET', `/api/services/1/availability?date=${D}&caretakerId=5`, T.anna), 200, j => j.length === 0);
await expect('availability: weekend is empty', call('GET', `/api/services/1/availability?date=${nextSaturday()}`, T.anna), 200, j => j.length === 0);
await expect('availability: date is required', call('GET', '/api/services/1/availability', T.anna), 400);
await expect('availability: no token', call('GET', `/api/services/1/availability?date=${D}`), 401);
await expect('availability: unknown service', call('GET', `/api/services/999/availability?date=${D}`, T.anna), 404);
await expect('availability: boarding ignores work hours (needs only a free caretaker)', call('GET', `/api/services/5/availability?date=${D}`, T.anna), 200,
  j => j.length > 0 && j[0].end.slice(0, 10) !== j[0].start.slice(0, 10));

console.log('--- calendar: booking uses the calendar');
const slot = h => ({ petId: 1, serviceId: 1, caretakerId: 4, start: `${D}T${h}` });
await expect('book at the weekend refused', call('POST', '/api/reservations', T.anna, { ...slot('10:00:00'), start: `${nextSaturday()}T10:00:00` }), 400, j => j.fields.start);
await expect('book in the lunch break refused', call('POST', '/api/reservations', T.anna, slot('13:00:00')), 400, j => j.fields.start);
await expect('book that ends in the break refused', call('POST', '/api/reservations', T.anna, slot('12:30:00')), 400, j => j.fields.start);
await expect('book after work refused', call('POST', '/api/reservations', T.anna, slot('17:30:00')), 400, j => j.fields.start);
await expect('book before work refused', call('POST', '/api/reservations', T.anna, slot('08:00:00')), 400, j => j.fields.start);
const first = await expect('book a free time', call('POST', '/api/reservations', T.anna, slot('15:00:00')), 201);
const second = await expect('2nd animal at the same time (capacity 2)', call('POST', '/api/reservations', T.jonas, { petId: 3, serviceId: 1, caretakerId: 4, start: `${D}T15:00:00` }), 201);
await expect('3rd animal refused (capacity 2 is full)', call('POST', '/api/reservations', T.admin, { ownerId: 7, petId: 2, serviceId: 3, caretakerId: 4, start: `${D}T15:00:00` }), 400, j => j.fields.start);
await expect('overlapping start 15:30 refused too', call('POST', '/api/reservations', T.admin, { ownerId: 7, petId: 1, serviceId: 1, caretakerId: 4, start: `${D}T15:30:00` }), 400, j => j.fields.start);
r = await call('GET', `/api/services/1/availability?date=${D}`, T.anna);
check('the full time is gone from the free times', !r.json.map(hhmm).includes('15:00') && !r.json.map(hhmm).includes('15:30') && r.json.map(hhmm).includes('16:00'), r.json.map(hhmm));
await expect('book without a caretaker: any free caretaker is enough', call('POST', '/api/reservations', T.anna, { petId: 1, serviceId: 1, start: `${D}T09:00:00` }), 201);
await expect('cancel frees the time', call('PATCH', `/api/reservations/${first.json.id}/status?to=CANCELLED`, T.anna), 200);
await expect('now the 3rd one can book', call('POST', '/api/reservations', T.admin, { ownerId: 7, petId: 2, serviceId: 3, caretakerId: 4, start: `${D}T15:00:00` }), 201);
await expect('edit to a time in the break refused', call('PUT', `/api/reservations/${second.json.id}`, T.jonas, { petId: 3, serviceId: 1, caretakerId: 4, start: `${D}T13:00:00` }), 400, j => j.fields.start);
await expect('edit to a free time ok (own booking is not counted twice)', call('PUT', `/api/reservations/${second.json.id}`, T.jonas, { petId: 3, serviceId: 1, caretakerId: 4, start: `${D}T15:00:00` }), 200);
await expect('assign the same caretaker again is fine (own booking is not counted twice)', call('PATCH', `/api/reservations/${second.json.id}/caretaker?caretakerId=4`, T.rasa), 200);

console.log('--- calendar: search by date and time');
await expect('services free on a weekday', call('GET', `/api/services?date=${D}`, T.anna), 200, j => j.some(s => s.id === 1));
await expect('services free on a weekday at 10:00', call('GET', `/api/services?date=${D}&time=10:00:00`, T.anna), 200, j => j.some(s => s.id === 1));
await expect('no service is free on a weekday at 03:00', call('GET', `/api/services?date=${D}&time=03:00:00`, T.anna), 200, j => !j.some(s => s.id === 1));
await expect('weekend: only boarding-like services without hours matter', call('GET', `/api/services?date=${nextSaturday()}&type=DOG_WALKING`, T.anna), 200, j => j.length === 0);
await expect('time without date refused', call('GET', '/api/services?time=10:00:00', T.anna), 400, j => j.fields.date);

console.log('--- calendar: who can change what');
await expect('calendar: the caretaker', call('GET', '/api/caretakers/4/calendar', T.tomas), 200, j => j.maxConcurrentAnimals === 2 && !j.usesDefaultHours && j.workHours.length === 5 && j.breaks.length === 1);
await expect('calendar: his manager', call('GET', '/api/caretakers/4/calendar', T.rasa), 200);
await expect('calendar: admin', call('GET', '/api/caretakers/4/calendar', T.admin), 200);
await expect('calendar: another manager refused', call('GET', '/api/caretakers/4/calendar', T.mantas), 403);
await expect('calendar: another caretaker refused', call('GET', '/api/caretakers/4/calendar', T.egle), 403);
await expect('calendar: owner refused', call('GET', '/api/caretakers/4/calendar', T.anna), 403);
await expect('calendar: unknown caretaker', call('GET', '/api/caretakers/999/calendar', T.admin), 404);
await expect('calendar: an independent caretaker has his own', call('GET', '/api/caretakers/6/calendar', T.lukas), 200);
await expect('day view: bookings and intervals', call('GET', `/api/caretakers/4/calendar/day?date=${D}`, T.tomas), 200,
  j => j.workIntervals.length === 1 && j.breaks.length === 1 && j.reservations.length >= 2 && j.maxConcurrentAnimals === 2);
await expect('day view: weekend has no work interval', call('GET', `/api/caretakers/4/calendar/day?date=${nextSaturday()}`, T.tomas), 200, j => j.workIntervals.length === 0);
await expect('day view: owner refused', call('GET', `/api/caretakers/4/calendar/day?date=${D}`, T.anna), 403);

console.log('--- calendar: capacity');
await expect('capacity by his manager', call('PATCH', '/api/caretakers/4/capacity?value=1', T.rasa), 200, j => j.maxConcurrentAnimals === 1);
await expect('capacity by another manager refused', call('PATCH', '/api/caretakers/4/capacity?value=5', T.mantas), 403);
await expect('capacity by an owner refused', call('PATCH', '/api/caretakers/4/capacity?value=5', T.anna), 403);
await expect('capacity 0 refused', call('PATCH', '/api/caretakers/4/capacity?value=0', T.tomas), 400, j => j.fields.value);
await expect('capacity 51 refused', call('PATCH', '/api/caretakers/4/capacity?value=51', T.tomas), 400);
await expect('capacity back to 2 by the caretaker', call('PATCH', '/api/caretakers/4/capacity?value=2', T.tomas), 200, j => j.maxConcurrentAnimals === 2);
await expect('caretaker answer shows the capacity', call('GET', '/api/caretakers/4', T.anna), 200, j => j.maxConcurrentAnimals === 2);

console.log('--- calendar: working hours and breaks');
const MON = nextMonday(10);
await expect('hours: overlap refused', call('PUT', '/api/caretakers/6/work-hours', T.lukas, { items: [{ dayOfWeek: 1, startTime: '09:00', endTime: '12:00' }, { dayOfWeek: 1, startTime: '11:00', endTime: '14:00' }] }), 400);
await expect('hours: end before start refused', call('PUT', '/api/caretakers/6/work-hours', T.lukas, { items: [{ dayOfWeek: 1, startTime: '12:00', endTime: '09:00' }] }), 400);
await expect('hours: bad weekday refused', call('PUT', '/api/caretakers/6/work-hours', T.lukas, { items: [{ dayOfWeek: 8, startTime: '09:00', endTime: '12:00' }] }), 400);
await expect('hours: missing list refused', call('PUT', '/api/caretakers/6/work-hours', T.lukas, {}), 400);
await expect('hours: by another caretaker refused', call('PUT', '/api/caretakers/6/work-hours', T.tomas, { items: [] }), 403);
await expect('hours: by an owner refused', call('PUT', '/api/caretakers/6/work-hours', T.anna, { items: [] }), 403);
// Lukas is independent (no company), so no service of a company is his. Use Tomas (company 1) for slots.
await expect('hours: Tomas works only Monday 10:00-12:00', call('PUT', '/api/caretakers/4/work-hours', T.tomas, { items: [{ dayOfWeek: 1, startTime: '10:00', endTime: '12:00' }] }), 200, j => j.workHours.length === 1 && !j.usesDefaultHours);
await expect('free times on that Monday', call('GET', `/api/services/1/availability?date=${MON}`, T.anna), 200, j => j.map(hhmm).join() === '10:00,10:30,11:00');
const TUE = new Date(new Date(MON + 'T12:00:00').getTime() + 86400000); const TUES = `${TUE.getFullYear()}-${String(TUE.getMonth() + 1).padStart(2, '0')}-${String(TUE.getDate()).padStart(2, '0')}`;
await expect('no free times on a Tuesday (he works only Monday now)', call('GET', `/api/services/1/availability?date=${TUES}`, T.anna), 200, j => j.length === 0);
await expect('breaks: lunch inside the Monday hours', call('PUT', '/api/caretakers/4/breaks', T.rasa, { items: [{ dayOfWeek: 1, startTime: '10:30', endTime: '11:00' }] }), 200, j => j.breaks.length === 1);
await expect('free times with the new break', call('GET', `/api/services/1/availability?date=${MON}`, T.anna), 200, j => j.map(hhmm).join() === '11:00');
await expect('breaks: end before start refused', call('PUT', '/api/caretakers/4/breaks', T.tomas, { items: [{ startTime: '12:00', endTime: '11:00' }] }), 400);
await expect('breaks: no break = no break', call('PUT', '/api/caretakers/4/breaks', T.tomas, { items: [] }), 200, j => j.breaks.length === 0);
await expect('free times without the break', call('GET', `/api/services/1/availability?date=${MON}`, T.anna), 200, j => j.map(hhmm).join() === '10:00,10:30,11:00');
await expect('hours: restore Monday-Friday 09:00-18:00', call('PUT', '/api/caretakers/4/work-hours', T.admin, { items: [1, 2, 3, 4, 5].map(d => ({ dayOfWeek: d, startTime: '09:00', endTime: '18:00' })) }), 200, j => j.workHours.length === 5);
await expect('breaks: restore lunch', call('PUT', '/api/caretakers/4/breaks', T.tomas, { items: [{ startTime: '13:00', endTime: '14:00' }] }), 200);

console.log('--- calendar: time off');
const off = await expect('time off (vacation) by the caretaker', call('POST', '/api/caretakers/4/time-off', T.tomas, { from: `${D}T00:00:00`, to: `${D}T12:00:00`, kind: 'VACATION', note: 'Gydytojas' }), 201, j => j.caretakerId === 4 && j.kind === 'VACATION');
r = await call('GET', `/api/services/1/availability?date=${D}`, T.anna);
check('time off removes the morning', r.json.length > 0 && r.json.every(s => s.start.slice(11, 16) >= '12:00'), r.json.map(hhmm));
await expect('book in the time off refused', call('POST', '/api/reservations', T.anna, slot('11:00:00')), 400, j => j.fields.start);
await expect('time off: to before from refused', call('POST', '/api/caretakers/4/time-off', T.tomas, { from: `${D}T12:00:00`, to: `${D}T10:00:00`, kind: 'UNAVAILABLE' }), 400, j => j.fields.to);
await expect('time off: kind missing refused', call('POST', '/api/caretakers/4/time-off', T.tomas, { from: `${D}T10:00:00`, to: `${D}T12:00:00` }), 400);
await expect('time off: by an owner refused', call('POST', '/api/caretakers/4/time-off', T.anna, { from: `${D}T10:00:00`, to: `${D}T12:00:00`, kind: 'VACATION' }), 403);
await expect('time off: by another manager refused', call('POST', '/api/caretakers/4/time-off', T.mantas, { from: `${D}T10:00:00`, to: `${D}T12:00:00`, kind: 'VACATION' }), 403);
await expect('time off: change by his manager', call('PUT', `/api/time-off/${off.json.id}`, T.rasa, { from: `${D}T00:00:00`, to: `${D}T09:30:00`, kind: 'UNAVAILABLE', note: 'x' }), 200, j => j.kind === 'UNAVAILABLE');
await expect('time off: delete by another caretaker refused', call('DELETE', `/api/time-off/${off.json.id}`, T.egle), 403);
await expect('time off: delete by the caretaker', call('DELETE', `/api/time-off/${off.json.id}`, T.tomas), 204);
await expect('time off: gone', call('DELETE', `/api/time-off/${off.json.id}`, T.tomas), 404);
await expect('time off: the 09:00 slot is back', call('GET', `/api/services/1/availability?date=${D}`, T.anna), 200, j => j.map(hhmm).includes('09:00'));
const coff = await expect('company time off by the manager', call('POST', '/api/companies/1/time-off', T.rasa, { from: `${D}T00:00:00`, to: `${D}T23:59:00`, kind: 'UNAVAILABLE', note: 'Remontas' }), 201, j => j.companyId === 1 && j.caretakerId === null);
await expect('company time off closes the whole day', call('GET', `/api/services/1/availability?date=${D}`, T.anna), 200, j => j.length === 0);
await expect('company time off does not touch another company', call('GET', `/api/services/5/availability?date=${D}`, T.anna), 200, j => j.length > 0);
await expect('company time off: another manager refused', call('POST', '/api/companies/1/time-off', T.mantas, { from: `${D}T00:00:00`, to: `${D}T23:59:00`, kind: 'UNAVAILABLE' }), 403);
await expect('company time off: caretaker refused', call('POST', '/api/companies/1/time-off', T.tomas, { from: `${D}T00:00:00`, to: `${D}T23:59:00`, kind: 'UNAVAILABLE' }), 403);
await expect('company time off list: manager', call('GET', '/api/companies/1/time-off', T.rasa), 200, j => j.length === 1);
await expect('company time off list: owner refused', call('GET', '/api/companies/1/time-off', T.anna), 403);
await expect('company time off: delete by admin', call('DELETE', `/api/time-off/${coff.json.id}`, T.admin), 204);
await expect('the day is open again', call('GET', `/api/services/1/availability?date=${D}`, T.anna), 200, j => j.length > 0);

console.log('--- calendar: default hours and blocked caretakers');
const fresh = await expect('new caretaker without hours', call('POST', '/api/caretakers', T.admin, { username: 'newcare', password: 'Slaptazodis1', email: 'newcare@x.lt', firstName: 'Nauja', lastName: 'Prižiūrėtoja', companyId: 1, experienceYears: 1 }), 201);
await expect('default hours are reported', call('GET', `/api/caretakers/${fresh.json.id}/calendar`, T.admin), 200, j => j.usesDefaultHours && j.workHours.length === 7 && j.maxConcurrentAnimals === 1);
await expect('default hours 08:00 start', call('GET', `/api/services/1/availability?date=${D}&caretakerId=${fresh.json.id}`, T.anna), 200, j => j[0].start.endsWith('08:00:00') && j.map(hhmm).includes('19:00'));
await expect('a blocked caretaker has no free times', (async () => {
  await call('PATCH', `/api/users/${fresh.json.id}/blocked?value=true`, T.admin);
  return call('GET', `/api/services/1/availability?date=${D}&caretakerId=${fresh.json.id}`, T.anna);
})(), 200, j => j.length === 0);
await expect('delete the new caretaker', call('DELETE', `/api/caretakers/${fresh.json.id}`, T.admin), 204);

// ================================================================== R2  search
console.log('--- search: rating, sorting, popularity, distance');
await expect('services carry rating + popularity', call('GET', '/api/services', T.anna), 200, j => j.every(s => 'companyRating' in s && 'popularity' in s && s.distanceKm === null));
await expect('minRating 4 keeps the rated company', call('GET', '/api/services?minRating=4', T.anna), 200, j => j.length > 0 && j.every(s => s.companyId === 2 && s.companyRating === 5));
await expect('minRating 5.1 refused', call('GET', '/api/services?minRating=6', T.anna), 400, j => j.fields.minRating);
await expect('sort by rating: best first', call('GET', '/api/services?sort=rating', T.anna), 200, j => j[0].companyId === 2 && j[j.length - 1].companyId === 1);
await expect('sort by rating asc', call('GET', '/api/services?sort=rating&dir=asc', T.anna), 200, j => j[0].companyId === 1);
await expect('sort by price (cheapest first)', call('GET', '/api/services?sort=price', T.anna), 200, j => j.every((s, i) => i === 0 || Number(j[i - 1].price) <= Number(s.price)));
await expect('sort by price desc', call('GET', '/api/services?sort=price&dir=desc', T.anna), 200, j => Number(j[0].price) === 40);
await expect('sort by popularity: most booked first', call('GET', '/api/services?sort=popularity', T.anna), 200, j => j.every((s, i) => i === 0 || j[i - 1].popularity >= s.popularity));
await expect('popularity counts live bookings, not cancelled ones', call('GET', '/api/services/3', T.anna), 200, j => j.popularity === 1);   // the seed booking is CANCELLED, the one made above is live
await expect('unknown sort refused', call('GET', '/api/services?sort=colour', T.anna), 400, j => j.fields.sort);
await expect('bad dir refused', call('GET', '/api/services?sort=price&dir=up', T.anna), 400, j => j.fields.dir);
const VILNIUS = 'lat=54.6872&lng=25.2797';
await expect('distance is filled when lat/lng are sent', call('GET', `/api/services?${VILNIUS}`, T.anna), 200, j => j.every(s => s.distanceKm !== null) && j.find(s => s.companyId === 1).distanceKm < 1 && j.find(s => s.companyId === 2).distanceKm > 80 && j.find(s => s.companyId === 2).distanceKm < 110);
await expect('sort by distance: nearest first', call('GET', `/api/services?${VILNIUS}&sort=distance`, T.anna), 200, j => j[0].companyId === 1 && j[j.length - 1].companyId === 2);
await expect('max distance 10 km', call('GET', `/api/services?${VILNIUS}&maxDistanceKm=10`, T.anna), 200, j => j.length > 0 && j.every(s => s.companyId === 1));
await expect('max distance 200 km keeps everything', call('GET', `/api/services?${VILNIUS}&maxDistanceKm=200`, T.anna), 200, j => j.length === 5);
await expect('distance sort without a position refused', call('GET', '/api/services?sort=distance', T.anna), 400, j => j.fields.lat);
await expect('max distance without a position refused', call('GET', '/api/services?maxDistanceKm=5', T.anna), 400);
await expect('filters combine (type + rating + sort)', call('GET', '/api/services?type=VETERINARY&minRating=3&sort=price', T.anna), 200, j => j.length === 1 && j[0].id === 4);
await expect('single service has the rating too', call('GET', '/api/services/4', T.anna), 200, j => j.companyRating === 5);

// ================================================================== R4  messages
console.log('--- messages');
// reservation 2: owner Jonas (8), caretaker Tomas (4), manager Rasa (2). Seed: 3 messages.
r = await expect('chat: owner reads', call('GET', '/api/reservations/2/messages', T.jonas), 200, j => j.length === 3);
const byId = Object.fromEntries(r.json.map(m => [m.id, m]));
check('own message is mine and not unread', byId[1].mine === true && byId[1].unread === false, byId[1]);
check('message from the caretaker is unread for the owner', byId[2].unread === true && byId[2].mine === false && byId[2].readAt === null, byId[2]);
check('message for everybody is unread for the owner', byId[3].unread === true && byId[3].recipientId === null, byId[3]);
check('message has sender, role and name', byId[2].senderName === 'Tomas Petraitis' && byId[2].senderRole === 'CARETAKER', byId[2]);
check('messages are in time order', r.json.map(m => m.id).join() === '1,2,3', r.json.map(m => m.id));
await expect('chat: the caretaker reads (message 1 was read)', call('GET', '/api/reservations/2/messages', T.tomas), 200, j => j.find(m => m.id === 1).unread === false && j.find(m => m.id === 1).readAt !== null && j.find(m => m.id === 3).unread === true);
await expect('chat: the manager reads', call('GET', '/api/reservations/2/messages', T.rasa), 200, j => j.length === 3 && j.every(m => m.unread === false));
await expect('chat: admin reads, nothing is unread for him', call('GET', '/api/reservations/2/messages', T.admin), 200, j => j.length === 3 && j.every(m => m.unread === false));
await expect('chat: a stranger owner gets 404', call('GET', '/api/reservations/2/messages', T.anna), 404);
await expect('chat: another caretaker gets 404', call('GET', '/api/reservations/2/messages', T.egle), 404);
await expect('chat: another company manager gets 404', call('GET', '/api/reservations/2/messages', T.mantas), 404);
await expect('chat: unknown reservation', call('GET', '/api/reservations/999/messages', T.admin), 404);
await expect('chat: no token', call('GET', '/api/reservations/2/messages'), 401);
await expect('unread summary of the owner', call('GET', '/api/messages/unread', T.jonas), 200, j => j.total === 2 && j.reservations.length === 1 && j.reservations[0].reservationId === 2 && j.reservations[0].unread === 2);
await expect('unread summary of the caretaker', call('GET', '/api/messages/unread', T.tomas), 200, j => j.total === 1);
await expect('unread summary of the manager (his own message is not unread)', call('GET', '/api/messages/unread', T.rasa), 200, j => j.total === 0);
await expect('unread summary of an owner without chats', call('GET', '/api/messages/unread', T.anna), 200, j => j.total === 0 && j.reservations.length === 0);
await expect('unread summary of admin', call('GET', '/api/messages/unread', T.admin), 200, j => j.total === 0);
await expect('participants', call('GET', '/api/reservations/2/participants', T.jonas), 200, j => j.map(p => p.id).sort().join() === '2,4,8' && j.find(p => p.id === 2).role === 'COMPANY_MANAGER');
await expect('participants: stranger 404', call('GET', '/api/reservations/2/participants', T.anna), 404);

console.log('--- messages: write');
const sent = await expect('owner writes to the caretaker', call('POST', '/api/reservations/2/messages', T.jonas, { body: '  Ačiū!  ', recipientId: 4 }), 201, j => j.body === 'Ačiū!' && j.mine && j.recipientId === 4 && j.readAt === null && !j.edited);
await expect('caretaker sees it as unread', call('GET', '/api/reservations/2/messages', T.tomas), 200, j => j.find(m => m.id === sent.json.id).unread === true);
await expect('the manager is not the recipient: not unread for him', call('GET', '/api/reservations/2/messages', T.rasa), 200, j => j.find(m => m.id === sent.json.id).unread === false);
await expect('manager writes to everybody', call('POST', '/api/reservations/2/messages', T.rasa, { body: 'Visiems' }), 201, j => j.recipientId === null);
await expect('write to a stranger refused', call('POST', '/api/reservations/2/messages', T.jonas, { body: 'x', recipientId: 7 }), 400, j => j.fields.recipientId);
await expect('write to yourself refused', call('POST', '/api/reservations/2/messages', T.jonas, { body: 'x', recipientId: 8 }), 400, j => j.fields.recipientId);
await expect('empty message refused', call('POST', '/api/reservations/2/messages', T.jonas, { body: '   ' }), 400, j => j.fields.body);
await expect('too long message refused', call('POST', '/api/reservations/2/messages', T.jonas, { body: 'a'.repeat(2001) }), 400, j => j.fields.body);
await expect('admin does not write', call('POST', '/api/reservations/2/messages', T.admin, { body: 'x' }), 403);
await expect('stranger cannot write (404)', call('POST', '/api/reservations/2/messages', T.anna, { body: 'x' }), 404);
await expect('mark read by the caretaker', call('PATCH', '/api/reservations/2/messages/read', T.tomas), 200, j => j.marked === 3);   // message 3, the one for him, and "Visiems"
await expect('caretaker has nothing unread now', call('GET', '/api/messages/unread', T.tomas), 200, j => j.total === 0);
await expect('the sender sees the read time', call('GET', '/api/reservations/2/messages', T.jonas), 200, j => j.find(m => m.id === sent.json.id).readAt !== null);
await expect('mark read again marks nothing', call('PATCH', '/api/reservations/2/messages/read', T.tomas), 200, j => j.marked === 0);
await expect('mark read: stranger 404', call('PATCH', '/api/reservations/2/messages/read', T.anna), 404);
await expect('mark read: admin marks nothing', call('PATCH', '/api/reservations/2/messages/read', T.admin), 200, j => j.marked === 0);

console.log('--- messages: edit and delete');
await expect('edit own message', call('PUT', `/api/messages/${sent.json.id}`, T.jonas, { body: 'Ačiū labai!' }), 200, j => j.body === 'Ačiū labai!' && j.edited === true && j.editedAt !== null);
await expect('edit shows in the list', call('GET', '/api/reservations/2/messages', T.tomas), 200, j => j.find(m => m.id === sent.json.id).edited === true);
await expect('edit somebody else\'s message refused', call('PUT', `/api/messages/${sent.json.id}`, T.tomas, { body: 'hack' }), 403);
await expect('admin does not edit', call('PUT', `/api/messages/${sent.json.id}`, T.admin, { body: 'hack' }), 403);
await expect('edit to empty refused', call('PUT', `/api/messages/${sent.json.id}`, T.jonas, { body: '' }), 400);
await expect('stranger edit 404', call('PUT', `/api/messages/${sent.json.id}`, T.anna, { body: 'hack' }), 404);
await expect('delete somebody else\'s message refused', call('DELETE', `/api/messages/${sent.json.id}`, T.tomas), 403);
await expect('delete own message', call('DELETE', `/api/messages/${sent.json.id}`, T.jonas), 204);
await expect('admin deletes any message', call('DELETE', '/api/messages/2', T.admin), 204);
await expect('deleted message is gone', call('GET', '/api/reservations/2/messages', T.jonas), 200, j => !j.some(m => m.id === 2 || m.id === sent.json.id));
await expect('delete unknown message', call('DELETE', '/api/messages/9999', T.admin), 404);

// ================================================================== R5  doing the service
console.log('--- service report');
// reservation 3: IN_PROGRESS, owner Greta (9), caretaker Egle (5), vet service 4 of company 2 (manager Mantas)
await expect('report: caretaker reads', call('GET', '/api/reservations/3/report', T.egle), 200, j => j.status === 'IN_PROGRESS' && j.actualStart !== null && j.actualEnd === null && j.incidents.length === 1 && j.photos.length === 0);
await expect('report: owner reads', call('GET', '/api/reservations/3/report', T.greta), 200);
await expect('report: manager of the company reads', call('GET', '/api/reservations/3/report', T.mantas), 200);
await expect('report: admin reads', call('GET', '/api/reservations/3/report', T.admin), 200);
await expect('report: other owner 404', call('GET', '/api/reservations/3/report', T.anna), 404);
await expect('report: other company manager 404', call('GET', '/api/reservations/3/report', T.rasa), 404);
await expect('report: other caretaker 404', call('GET', '/api/reservations/3/report', T.tomas), 404);
await expect('report: no token', call('GET', '/api/reservations/3/report'), 401);
await expect('report: caretaker writes', call('PUT', '/api/reservations/3/report', T.egle, { actionsDescription: 'Apžiūrėta, paskirti vaistai', fed: true }), 200, j => j.actionsDescription === 'Apžiūrėta, paskirti vaistai' && j.fed === true);
await expect('report: saved', call('GET', '/api/reservations/3/report', T.greta), 200, j => j.fed === true && j.actionsDescription.startsWith('Apžiūrėta'));
await expect('report: distance only for walking (vet refused)', call('PUT', '/api/reservations/3/report', T.egle, { walkDistanceKm: 2.5 }), 400, j => j.fields.walkDistanceKm);
await expect('report: negative distance refused', call('PUT', '/api/reservations/3/report', T.egle, { walkDistanceKm: -1 }), 400, j => j.fields.walkDistanceKm);
await expect('report: too long text refused', call('PUT', '/api/reservations/3/report', T.egle, { actionsDescription: 'a'.repeat(2001) }), 400, j => j.fields.actionsDescription);
await expect('report: the owner cannot write', call('PUT', '/api/reservations/3/report', T.greta, { fed: false }), 403);
await expect('report: the manager cannot write', call('PUT', '/api/reservations/3/report', T.mantas, { fed: false }), 403);
await expect('report: another caretaker 404', call('PUT', '/api/reservations/3/report', T.tomas, { fed: false }), 404);
await expect('report: not while CONFIRMED (409)', call('PUT', '/api/reservations/2/report', T.tomas, { fed: true }), 409);
await expect('report: admin may write', call('PUT', '/api/reservations/3/report', T.admin, { actionsDescription: 'Admin pataisė', fed: false }), 200, j => j.fed === false);

console.log('--- service report: start / finish times and the walking distance');
const walkStart = future(9, 11);
const walk = await expect('book a dog walk', call('POST', '/api/reservations', T.anna, { petId: 1, serviceId: 1, caretakerId: 4, start: walkStart }), 201);
const wid = walk.json.id;
await expect('report not before the visit starts', call('PUT', `/api/reservations/${wid}/report`, T.tomas, { fed: true }), 409);
await expect('walk: confirm', call('PATCH', `/api/reservations/${wid}/status?to=CONFIRMED`, T.rasa), 200);
await expect('walk: start sets the real start time', call('PATCH', `/api/reservations/${wid}/status?to=IN_PROGRESS`, T.tomas), 200);
r = await expect('walk: report has the real start', call('GET', `/api/reservations/${wid}/report`, T.anna), 200, j => j.actualStart !== null && j.actualEnd === null);
await expect('walk: report with the distance', call('PUT', `/api/reservations/${wid}/report`, T.tomas, { actionsDescription: 'Ėjome parke', fed: true, walkDistanceKm: 3.5 }), 200, j => Number(j.walkDistanceKm) === 3.5);
await expect('walk: finish sets the real end time', call('PATCH', `/api/reservations/${wid}/status?to=COMPLETED`, T.tomas), 200);
await expect('walk: report is complete', call('GET', `/api/reservations/${wid}/report`, T.anna), 200, j => j.actualEnd !== null && j.actualEnd >= j.actualStart && Number(j.walkDistanceKm) === 3.5 && j.status === 'COMPLETED');
await expect('walk: the report can still be corrected when COMPLETED', call('PUT', `/api/reservations/${wid}/report`, T.tomas, { actionsDescription: 'Ėjome parke 1 val.', fed: true, walkDistanceKm: 4 }), 200, j => Number(j.walkDistanceKm) === 4);

console.log('--- service photos');
const photo = await expect('upload a JPEG (caretaker)', upload(`/api/reservations/${wid}/photos`, T.tomas, JPEG, 'image/jpeg', 'suo.jpg'), 201, j => j.url.startsWith('/api/photos/') && j.originalName === 'suo.jpg' && j.uploadedBy === 4);
await expect('upload a PNG', upload(`/api/reservations/${wid}/photos`, T.tomas, PNG, 'image/png', 'a.png'), 201);
await expect('upload by an owner refused', upload(`/api/reservations/${wid}/photos`, T.anna, JPEG, 'image/jpeg'), 403);
await expect('upload by another caretaker 404', upload(`/api/reservations/${wid}/photos`, T.egle, JPEG, 'image/jpeg'), 404);
await expect('upload a text file refused', upload(`/api/reservations/${wid}/photos`, T.tomas, Buffer.from('hello, I am not a picture'), 'text/plain', 'a.txt'), 400, j => j.fields.file);
await expect('upload text pretending to be a JPEG refused', upload(`/api/reservations/${wid}/photos`, T.tomas, Buffer.from('<?php echo 1; ?>'), 'image/jpeg', 'evil.jpg'), 400, j => j.fields.file);
await expect('upload bigger than 5 MB refused', upload(`/api/reservations/${wid}/photos`, T.tomas, Buffer.concat([JPEG, Buffer.alloc(6 * 1024 * 1024)]), 'image/jpeg'), 400, j => j.fields.file);
await expect('upload without a file refused', upload(`/api/reservations/${wid}/photos`, T.tomas, null, null), 400, j => j.fields.file);
await expect('upload with a path in the file name is harmless', upload(`/api/reservations/${wid}/photos`, T.tomas, JPEG, 'image/jpeg', '../../evil.jpg'), 201);
await expect('upload while CONFIRMED refused', upload('/api/reservations/2/photos', T.tomas, JPEG, 'image/jpeg'), 409);
await expect('upload: no token', upload(`/api/reservations/${wid}/photos`, null, JPEG, 'image/jpeg'), 401);
await expect('photo list (owner)', call('GET', `/api/reservations/${wid}/photos`, T.anna), 200, j => j.length === 3);
let pic = await download(photo.json.url, T.anna);
check('owner downloads the picture', pic.status === 200 && pic.type === 'image/jpeg' && pic.bytes.equals(JPEG), { status: pic.status, type: pic.type });
pic = await download(photo.json.url, T.rasa);
check('manager of the company downloads it', pic.status === 200, pic.status);
pic = await download(photo.json.url, T.greta);
check('a stranger gets 404 for the picture', pic.status === 404, pic.status);
pic = await download(photo.json.url, null);
check('no token: 401 for the picture', pic.status === 401, pic.status);
pic = await download('/api/photos/99999', T.admin);
check('unknown photo 404', pic.status === 404, pic.status);
await expect('delete a photo: the owner is not the uploader', call('DELETE', `/api/photos/${photo.json.id}`, T.anna), 403);
await expect('delete a photo: stranger 404', call('DELETE', `/api/photos/${photo.json.id}`, T.greta), 404);
await expect('delete a photo: the uploader', call('DELETE', `/api/photos/${photo.json.id}`, T.tomas), 204);
await expect('photo is gone', call('GET', `/api/reservations/${wid}/photos`, T.anna), 200, j => j.length === 2 && !j.some(p => p.id === photo.json.id));
pic = await download(photo.json.url, T.admin);
check('deleted photo gives 404', pic.status === 404, pic.status);
await expect('admin deletes any photo', call('DELETE', `/api/photos/${(await call('GET', `/api/reservations/${wid}/photos`, T.admin)).json[0].id}`, T.admin), 204);

console.log('--- service incidents');
const inc = await expect('caretaker reports an incident', call('POST', `/api/reservations/${wid}/incidents`, T.tomas, { description: 'Šuo nubėgo nuo pavadėlio, bet grįžo.' }), 201, j => j.reportedById === 4 && j.reportedByName === 'Tomas Petraitis');
await expect('incident: owner reads', call('GET', `/api/reservations/${wid}/incidents`, T.anna), 200, j => j.length === 1);
await expect('incident: appears in the report', call('GET', `/api/reservations/${wid}/report`, T.anna), 200, j => j.incidents.length === 1 && j.photos.length === 1);
await expect('incident: empty text refused', call('POST', `/api/reservations/${wid}/incidents`, T.tomas, { description: ' ' }), 400, j => j.fields.description);
await expect('incident: owner cannot report', call('POST', `/api/reservations/${wid}/incidents`, T.anna, { description: 'x' }), 403);
await expect('incident: stranger 404', call('POST', `/api/reservations/${wid}/incidents`, T.egle, { description: 'x' }), 404);
await expect('incident: not while CONFIRMED (409)', call('POST', '/api/reservations/2/incidents', T.tomas, { description: 'x' }), 409);
await expect('incident: delete by the owner refused', call('DELETE', `/api/incidents/${inc.json.id}`, T.anna), 403);
await expect('incident: delete by the reporter', call('DELETE', `/api/incidents/${inc.json.id}`, T.tomas), 204);
await expect('incident: admin deletes the seeded one', call('DELETE', '/api/incidents/1', T.admin), 204);
await expect('incident: unknown', call('DELETE', '/api/incidents/9999', T.admin), 404);

console.log('--- reservation delete cleans up');
await expect('admin deletes the walk (photos + incidents go too)', call('DELETE', `/api/reservations/${wid}`, T.admin), 204);
await expect('its photos are gone', call('GET', `/api/reservations/${wid}/photos`, T.admin), 404);
await expect('admin deletes reservation 2 (messages go too)', call('DELETE', '/api/reservations/2', T.admin), 204);
await expect('its messages are gone', call('GET', '/api/reservations/2/messages', T.admin), 404);

// ================================================================== R6  comments
console.log('--- comments: reading');
// seed: caretaker 5 (Egle): 1 (Anna) -> 2 (Egle) -> 3 (Jonas);  company 1: 4 (Greta)
r = await expect('tree of a caretaker profile', call('GET', '/api/caretakers/5/comments', T.anna), 200, j => j.length === 1 && j[0].id === 1 && j[0].replies.length === 1 && j[0].replies[0].id === 2 && j[0].replies[0].replies[0].id === 3 && j[0].replies[0].replies[0].replies.length === 0);
check('author, parent and mine are filled', r.json[0].authorName === 'Anna Kazlauskienė' && r.json[0].mine === true && r.json[0].parentId === null && r.json[0].replies[0].parentId === 1 && r.json[0].replies[0].mine === false, r.json[0]);
await expect('flat list', call('GET', '/api/caretakers/5/comments?flat=true', T.anna), 200, j => j.map(c => c.id).join() === '1,2,3' && j.every(c => c.replies.length === 0) && j[2].parentId === 2);
await expect('company profile', call('GET', '/api/companies/1/comments', T.anna), 200, j => j.length === 1 && j[0].id === 4 && j[0].companyId === 1 && j[0].caretakerId === null);
await expect('empty profile', call('GET', '/api/caretakers/4/comments', T.anna), 200, j => j.length === 0);
await expect('unknown caretaker', call('GET', '/api/caretakers/999/comments', T.anna), 404);
await expect('unknown company', call('GET', '/api/companies/999/comments', T.anna), 404);
await expect('no token', call('GET', '/api/caretakers/5/comments'), 401);

console.log('--- comments: writing and replying');
const top = await expect('a new top comment (owner)', call('POST', '/api/caretakers/5/comments', T.greta, { body: '  Ar dirbate savaitgaliais?  ' }), 201, j => j.parentId === null && j.body === 'Ar dirbate savaitgaliais?' && j.mine && j.replies.length === 0);
const ans = await expect('the caretaker answers', call('POST', '/api/caretakers/5/comments', T.egle, { body: 'Ne, tik darbo dienomis.', parentId: top.json.id }), 201, j => j.parentId === top.json.id && j.authorRole === 'CARETAKER');
const ans2 = await expect('an answer to the answer (another user)', call('POST', '/api/caretakers/5/comments', T.jonas, { body: 'O vakarais?', parentId: ans.json.id }), 201);
await expect('a manager can answer too', call('POST', '/api/caretakers/5/comments', T.mantas, { body: 'Iki 18 val.', parentId: ans2.json.id }), 201);
await expect('admin can comment', call('POST', '/api/companies/2/comments', T.admin, { body: 'Sveiki' }), 201, j => j.companyId === 2 && j.caretakerId === null);
await expect('an answer from another profile refused', call('POST', '/api/caretakers/5/comments', T.anna, { body: 'x', parentId: 4 }), 400, j => j.fields.parentId);
await expect('an answer to a missing comment refused', call('POST', '/api/caretakers/5/comments', T.anna, { body: 'x', parentId: 9999 }), 400, j => j.fields.parentId);
await expect('comment on a missing profile', call('POST', '/api/caretakers/999/comments', T.anna, { body: 'x' }), 404);
await expect('empty comment refused', call('POST', '/api/caretakers/5/comments', T.anna, { body: '  ' }), 400, j => j.fields.body);
await expect('too long comment refused', call('POST', '/api/companies/1/comments', T.anna, { body: 'a'.repeat(2001) }), 400, j => j.fields.body);
await expect('no token', call('POST', '/api/companies/1/comments', null, { body: 'x' }), 401);
r = await call('GET', '/api/caretakers/5/comments', T.anna);
const mine = r.json.find(c => c.id === top.json.id);
check('the thread is 4 levels deep', mine && mine.replies[0].replies[0].replies[0].body === 'Iki 18 val.', mine);

console.log('--- comments: no depth limit');
let parent = ans2.json.id;
for (let i = 0; i < 60; i++) {
  const x = await call('POST', '/api/caretakers/5/comments', i % 2 ? T.anna : T.jonas, { body: 'atsakymas ' + i, parentId: parent });
  if (x.status !== 201) { check('deep reply ' + i, false, x); break; }
  parent = x.json.id;
}
r = await call('GET', '/api/caretakers/5/comments', T.anna);
let depth = 0, node = r.json.find(c => c.id === top.json.id);
while (node && node.replies.length) { node = node.replies[node.replies.length - 1]; depth++; }
check('a thread of 60+ answers is returned as a tree (depth ' + depth + ')', depth >= 62, depth);

console.log('--- comments: edit and remove');
await expect('edit own comment', call('PUT', '/api/comments/1', T.anna, { body: 'Ar Eglė prižiūri ir triušius bei žiurkėnus?' }), 200, j => j.edited === true && j.editedAt !== null && j.body.includes('žiurkėnus'));
await expect('edit shows in the tree', call('GET', '/api/caretakers/5/comments', T.anna), 200, j => j.find(c => c.id === 1).edited === true);
await expect('edit somebody else\'s refused', call('PUT', '/api/comments/1', T.jonas, { body: 'hack' }), 403);
await expect('even the provider cannot edit a visitor\'s comment', call('PUT', '/api/comments/1', T.egle, { body: 'hack' }), 403);
await expect('admin cannot edit it either', call('PUT', '/api/comments/1', T.admin, { body: 'hack' }), 403);
await expect('edit to empty refused', call('PUT', '/api/comments/1', T.anna, { body: '' }), 400);
await expect('edit unknown', call('PUT', '/api/comments/99999', T.anna, { body: 'x' }), 404);
await expect('remove by the author refused (only admin)', call('DELETE', '/api/comments/1', T.anna), 403);
await expect('remove by the provider refused', call('DELETE', '/api/comments/1', T.egle), 403);
await expect('remove by a manager refused', call('DELETE', '/api/comments/1', T.mantas), 403);
await expect('admin removes (hides) a comment', call('DELETE', '/api/comments/2', T.admin), 204);
r = await call('GET', '/api/caretakers/5/comments', T.anna);
const hidden = r.json[0].replies[0];
check('removed comment is hidden but its answers stay', hidden.id === 2 && hidden.removed === true && hidden.body === null && hidden.authorName === null && hidden.mine === false && hidden.replies.length === 1 && hidden.replies[0].id === 3, hidden);
await expect('removed comment can not be edited', call('PUT', '/api/comments/2', T.egle, { body: 'x' }), 409);
await expect('no answer to a removed comment', call('POST', '/api/caretakers/5/comments', T.anna, { body: 'x', parentId: 2 }), 400, j => j.fields.parentId);
await expect('answering the answer of a removed comment still works', call('POST', '/api/caretakers/5/comments', T.anna, { body: 'x', parentId: 3 }), 201);
await expect('admin hard-deletes a branch', call('DELETE', `/api/comments/${top.json.id}?hard=true`, T.admin), 204);
r = await call('GET', '/api/caretakers/5/comments?flat=true', T.anna);
check('the whole branch is gone', !r.json.some(c => c.id === top.json.id || c.id === ans.json.id || c.id === ans2.json.id), r.json.map(c => c.id));
await expect('hard delete of company comment', call('DELETE', '/api/comments/4?hard=true', T.admin), 204);
await expect('delete unknown comment', call('DELETE', '/api/comments/99999', T.admin), 404);

finish();
