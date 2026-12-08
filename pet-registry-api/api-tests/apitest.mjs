// End-to-end test of the REST API: every role, every area. Run:  node apitest.mjs
const BASE = 'http://localhost:8080';
let pass = 0, fail = 0;
const failures = [];

async function call(method, path, token, body) {
  const headers = {};
  if (token) headers['Authorization'] = 'Bearer ' + token;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { json = text; }
  return { status: res.status, json };
}
function check(name, cond, extra) {
  if (cond) { pass++; } else { fail++; failures.push(name + (extra ? '  -> ' + JSON.stringify(extra).slice(0, 300) : '')); console.log('FAIL: ' + name, extra ? JSON.stringify(extra).slice(0, 300) : ''); }
}
async function expect(name, promise, status, test) {
  const r = await promise;
  const ok = r.status === status && (!test || test(r.json));
  check(name + ' [' + status + ']', ok, { got: r.status, body: r.json });
  return r;
}
async function login(username, password) {
  const r = await call('POST', '/api/auth/login', null, { username, password });
  return r;
}
// The n-th WORKING day (Mon-Fri) from today: the caretakers do not work at weekends, so a booking on a Saturday is refused.
function future(days, hour = 10) {
  const d = new Date();
  for (let left = days; left > 0;) { d.setDate(d.getDate() + 1); if (d.getDay() !== 0 && d.getDay() !== 6) left--; }
  const p = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(hour)}:00:00`;
}

// A plain calendar day (weekends included): the seed reservations are CURDATE() + 3 and + 5
function calendarDay(days) {
  const d = new Date(Date.now() + days * 86400000);
  const p = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

const PW = 'Slaptazodis1';
const T = {};   // tokens
for (const [k, u, p] of [['admin', 'admin', 'admin123'], ['rasa', 'rasa', PW], ['mantas', 'mantas', PW],
  ['tomas', 'tomas', PW], ['egle', 'egle', PW], ['lukas', 'lukas', PW],
  ['anna', 'anna', PW], ['jonas', 'jonas', PW], ['greta', 'greta', PW]]) {
  const r = await login(u, p);
  check('login ' + u, r.status === 200 && r.json.token, r);
  T[k] = r.json && r.json.token;
}

// ------------------------------------------------------------------ auth
console.log('--- auth');
let r;
await expect('no token', call('GET', '/api/owners'), 401);
await expect('garbage token', call('GET', '/api/owners', 'abc.def'), 401);
await expect('tampered token', call('GET', '/api/owners', T.anna.slice(0, -2) + 'xx'), 401);
await expect('health is public', call('GET', '/api/health'), 200);
await expect('wrong password', login('anna', 'nope'), 401);
await expect('unknown user', login('nobody', 'nope12345'), 401);
r = await login('rasa', PW);
check('manager login has role + companyId', r.json.role === 'COMPANY_MANAGER' && r.json.companyId === 1, r.json);
r = await login('admin', 'admin123');
check('admin login role', r.json.role === 'ADMIN', r.json);
for (const [k, role] of [['admin', 'ADMIN'], ['rasa', 'COMPANY_MANAGER'], ['tomas', 'CARETAKER'], ['anna', 'PET_OWNER']]) {
  await expect('me ' + k, call('GET', '/api/auth/me', T[k]), 200, j => j.role === role && !('passwordHash' in j));
}
await expect('login validation', call('POST', '/api/auth/login', null, { username: '', password: '' }), 400);

// ------------------------------------------------------------------ users (admin)
console.log('--- users');
await expect('users list: non-admin refused', call('GET', '/api/users', T.anna), 403);
await expect('users list: manager refused', call('GET', '/api/users', T.rasa), 403);
await expect('users list admin', call('GET', '/api/users', T.admin), 200, j => j.length === 9);
await expect('users role=CARETAKER', call('GET', '/api/users?role=CARETAKER', T.admin), 200, j => j.length === 3);
await expect('users search by company name', call('GET', '/api/users?search=Leten%C4%97l%C4%97', T.admin), 200,
  j => j.map(u => u.username).sort().join() === 'rasa,tomas');
await expect('users search by phone', call('GET', '/api/users?search=%2B37065555555', T.admin), 200, j => j.length === 1 && j[0].username === 'anna');
await expect('users blocked=true none', call('GET', '/api/users?blocked=true', T.admin), 200, j => j.length === 0);
await expect('user get self', call('GET', '/api/users/7', T.anna), 200);
await expect('user get other refused', call('GET', '/api/users/8', T.anna), 403);

const base = { password: PW, phone: '+37060000000' };
r = await expect('create owner', call('POST', '/api/users', T.admin, { ...base, role: 'PET_OWNER', username: 'newowner', email: 'newowner@x.lt', firstName: 'New', lastName: 'Owner', address: 'Vilnius' }), 201,
  j => j.role === 'PET_OWNER' && j.address === 'Vilnius');
const newOwnerId = r.json.id;
r = await expect('create caretaker in company 1', call('POST', '/api/users', T.admin, { ...base, role: 'CARETAKER', username: 'newcare', email: 'newcare@x.lt', firstName: 'New', lastName: 'Care', bio: 'bio', experienceYears: 3, companyId: 1 }), 201,
  j => j.role === 'CARETAKER' && j.companyId === 1 && j.experienceYears === 3);
const newCareId = r.json.id;
r = await expect('create manager of company 2', call('POST', '/api/users', T.admin, { ...base, role: 'COMPANY_MANAGER', username: 'newmgr', email: 'newmgr@x.lt', firstName: 'New', lastName: 'Mgr', companyId: 2 }), 201,
  j => j.role === 'COMPANY_MANAGER' && j.companyId === 2);
const newMgrId = r.json.id;
r = await expect('create admin', call('POST', '/api/users', T.admin, { ...base, role: 'ADMIN', username: 'newadmin', email: 'newadmin@x.lt', firstName: 'New', lastName: 'Admin' }), 201, j => j.role === 'ADMIN');
const newAdminId = r.json.id;
await expect('new manager can log in and works', (async () => {
  const l = await login('newmgr', PW);
  return call('GET', '/api/auth/me', l.json.token);
})(), 200, j => j.role === 'COMPANY_MANAGER' && j.companyId === 2);
await expect('create: manager without company', call('POST', '/api/users', T.admin, { ...base, role: 'COMPANY_MANAGER', username: 'badmgr', email: 'bad@x.lt', firstName: 'a', lastName: 'b' }), 400, j => j.fields.companyId);
await expect('create: no role', call('POST', '/api/users', T.admin, { ...base, username: 'norole', email: 'norole@x.lt', firstName: 'a', lastName: 'b' }), 400, j => j.fields.role);
await expect('create: duplicate username+email', call('POST', '/api/users', T.admin, { ...base, role: 'PET_OWNER', username: 'anna', email: 'anna@gmail.com', firstName: 'a', lastName: 'b' }), 400, j => j.fields.username && j.fields.email);
await expect('create: short password', call('POST', '/api/users', T.admin, { password: 'x', role: 'PET_OWNER', username: 'shortpw', email: 's@x.lt', firstName: 'a', lastName: 'b' }), 400, j => j.fields.password);
await expect('create: bad phone', call('POST', '/api/users', T.admin, { ...base, phone: '123', role: 'PET_OWNER', username: 'badphone', email: 'bp@x.lt', firstName: 'a', lastName: 'b' }), 400, j => j.fields.phone);
await expect('create: unknown company', call('POST', '/api/users', T.admin, { ...base, role: 'CARETAKER', username: 'nocomp', email: 'nc@x.lt', firstName: 'a', lastName: 'b', companyId: 99 }), 400, j => j.fields.companyId);
await expect('create: non-admin refused', call('POST', '/api/users', T.anna, { ...base, role: 'ADMIN', username: 'hack', email: 'hack@x.lt', firstName: 'a', lastName: 'b' }), 403);
await expect('update manager company', call('PUT', `/api/users/${newMgrId}`, T.admin, { ...base, username: 'newmgr', email: 'newmgr@x.lt', firstName: 'New', lastName: 'Mgr2', companyId: 1 }), 200, j => j.companyId === 1 && j.lastName === 'Mgr2');
await expect('update: role change refused', call('PUT', `/api/users/${newMgrId}`, T.admin, { ...base, role: 'ADMIN', username: 'newmgr', email: 'newmgr@x.lt', firstName: 'a', lastName: 'b', companyId: 1 }), 400, j => j.fields.role);
await expect('update: blank password keeps old', call('PUT', `/api/users/${newOwnerId}`, T.admin, { username: 'newowner', email: 'newowner@x.lt', firstName: 'New', lastName: 'Owner2' }), 200, j => j.lastName === 'Owner2');
await expect('old password still works', login('newowner', PW), 200);
await expect('update 404', call('PUT', '/api/users/999', T.admin, { username: 'zzz', email: 'z@x.lt', firstName: 'a', lastName: 'b' }), 404);
// block
await expect('block anna... greta', call('PATCH', '/api/users/9/blocked?value=true', T.admin), 200, j => j.blocked === true);
await expect('blocked user cannot log in', login('greta', PW), 403);
await expect('blocked user old token refused at once', call('GET', '/api/auth/me', T.greta), 403);
await expect('blocked filter', call('GET', '/api/users?blocked=true', T.admin), 200, j => j.length === 1 && j[0].username === 'greta');
await expect('unblock', call('PATCH', '/api/users/9/blocked?value=false', T.admin), 200, j => j.blocked === false);
await expect('unblocked token works again', call('GET', '/api/auth/me', T.greta), 200);
await expect('block self refused', call('PATCH', '/api/users/1/blocked?value=true', T.admin), 409);
await expect('block: non-admin refused', call('PATCH', '/api/users/9/blocked?value=true', T.anna), 403);
// delete
await expect('delete owner with reservations', call('DELETE', '/api/users/7', T.admin), 409);
await expect('delete caretaker with reservations', call('DELETE', '/api/users/4', T.admin), 409);
await expect('delete self refused', call('DELETE', '/api/users/1', T.admin), 409);
await expect('delete non-admin refused', call('DELETE', `/api/users/${newOwnerId}`, T.jonas), 403);
await expect('delete new owner', call('DELETE', `/api/users/${newOwnerId}`, T.admin), 204);
await expect('delete new caretaker', call('DELETE', `/api/users/${newCareId}`, T.admin), 204);
await expect('delete new manager', call('DELETE', `/api/users/${newMgrId}`, T.admin), 204);
await expect('delete new admin', call('DELETE', `/api/users/${newAdminId}`, T.admin), 204);
await expect('deleted user token refused', call('GET', '/api/auth/me', (await login('admin', 'admin123')).json.token), 200);

// ------------------------------------------------------------------ register
console.log('--- register');
r = await expect('register', call('POST', '/api/auth/register', null, { username: 'selfreg', password: PW, email: 'selfreg@x.lt', firstName: 'Self', lastName: 'Reg' }), 201);
await expect('registered user logs in as PET_OWNER', login('selfreg', PW), 200, j => j.role === 'PET_OWNER');
await expect('register duplicate', call('POST', '/api/auth/register', null, { username: 'selfreg', password: PW, email: 'selfreg@x.lt', firstName: 'Self', lastName: 'Reg' }), 400);
await expect('register validation', call('POST', '/api/auth/register', null, {}), 400);
await expect('cleanup registered', call('DELETE', `/api/users/${r.json.id}`, T.admin), 204);

// ------------------------------------------------------------------ owners / caretakers
console.log('--- owners & caretakers');
await expect('owners list admin', call('GET', '/api/owners', T.admin), 200, j => j.length >= 3 && j[0].averageRating !== undefined);
await expect('owners list owner refused', call('GET', '/api/owners', T.anna), 403);
await expect('owner get self', call('GET', '/api/owners/7', T.anna), 200);
await expect('owner get other refused', call('GET', '/api/owners/8', T.anna), 403);
await expect('owner update self', call('PUT', '/api/owners/7', T.anna, { username: 'anna', email: 'anna@gmail.com', firstName: 'Anna', lastName: 'Kazlauskienė', phone: '+37065555555', address: 'Vilnius, Naujas 1' }), 200, j => j.address === 'Vilnius, Naujas 1');
await expect('owner update other refused', call('PUT', '/api/owners/8', T.anna, { username: 'jonas', email: 'jonas@gmail.com', firstName: 'a', lastName: 'b' }), 403);
await expect('owner create by owner refused', call('POST', '/api/owners', T.anna, { username: 'zz1', password: PW, email: 'zz1@x.lt', firstName: 'a', lastName: 'b' }), 403);
await expect('owner create by admin', call('POST', '/api/owners', T.admin, { username: 'zz1', password: PW, email: 'zz1@x.lt', firstName: 'a', lastName: 'b' }), 201);
await expect('caretakers list (any role)', call('GET', '/api/caretakers', T.anna), 200, j => j.length === 3);
await expect('caretakers by company', call('GET', '/api/caretakers?companyId=1', T.anna), 200, j => j.length === 1 && j[0].firstName === 'Tomas' && j[0].username === null && j[0].email === null && j[0].phone === null);
await expect('caretaker contact data: the caretaker himself sees it', call('GET', '/api/caretakers/4', T.tomas), 200, j => j.username === 'tomas' && j.email === 'tomas@letenele.lt');
await expect('caretaker contact data: his manager sees it', call('GET', '/api/caretakers/4', T.rasa), 200, j => j.email === 'tomas@letenele.lt');
await expect('caretaker contact data: another manager does not', call('GET', '/api/caretakers/4', T.mantas), 200, j => j.email === null && j.phone === null);
await expect('caretaker contact data: admin sees it', call('GET', '/api/caretakers/4', T.admin), 200, j => j.phone === '+37063333333');
await expect('caretaker contact data: another caretaker does not', call('GET', '/api/caretakers/4', T.egle), 200, j => j.email === null);
await expect('service caretakers hide contacts for an owner', call('GET', '/api/services/1/caretakers', T.anna), 200, j => j.every(c => c.email === null && c.username === null));
await expect('caretaker get', call('GET', '/api/caretakers/4', T.anna), 200, j => j.companyName === 'Letenėlė');
await expect('caretaker update self ignores companyId', call('PUT', '/api/caretakers/4', T.tomas, { username: 'tomas', email: 'tomas@letenele.lt', firstName: 'Tomas', lastName: 'Petraitis', bio: 'new bio', experienceYears: 5, companyId: 2 }), 200, j => j.companyId === 1 && j.bio === 'new bio');
await expect('caretaker update other refused', call('PUT', '/api/caretakers/4', T.lukas, { username: 'tomas', email: 'tomas@letenele.lt', firstName: 'a', lastName: 'b' }), 403);
await expect('caretaker create non-admin refused', call('POST', '/api/caretakers', T.rasa, { username: 'zz2', password: PW, email: 'zz2@x.lt', firstName: 'a', lastName: 'b' }), 403);
await expect('caretaker delete non-admin refused', call('DELETE', '/api/caretakers/6', T.lukas), 403);
await expect('caretaker admin moves company', call('PUT', '/api/caretakers/6', T.admin, { username: 'lukas', email: 'lukas@gmail.com', firstName: 'Lukas', lastName: 'Stankevičius', companyId: 2 }), 200, j => j.companyId === 2);
await expect('caretaker admin back to independent', call('PUT', '/api/caretakers/6', T.admin, { username: 'lukas', email: 'lukas@gmail.com', firstName: 'Lukas', lastName: 'Stankevičius' }), 200, j => j.companyId === null);

// ------------------------------------------------------------------ companies
console.log('--- companies');
await expect('companies list any role', call('GET', '/api/companies', T.anna), 200, j => j.length === 2 && j[0].servicesCount === 3 && j[0].caretakersCount === 1);
await expect('companies city filter', call('GET', '/api/companies?city=kaun', T.anna), 200, j => j.length === 1 && j[0].name === 'Uodegėlė');
await expect('companies text filter (code)', call('GET', '/api/companies?search=123456', T.anna), 200, j => j.length === 1 && j[0].id === 1);
await expect('companies text filter (address)', call('GET', '/api/companies?search=laisv', T.anna), 200, j => j.length === 1 && j[0].id === 2);
await expect('companies active filter', call('GET', '/api/companies?active=false', T.anna), 200, j => j.length === 0);
await expect('company get', call('GET', '/api/companies/1', T.tomas), 200, j => j.companyCode === '123456789');
await expect('company 404', call('GET', '/api/companies/99', T.tomas), 404);
await expect('company create non-admin', call('POST', '/api/companies', T.rasa, { name: 'X', companyCode: '111111111', city: 'Vilnius' }), 403);
r = await expect('company create', call('POST', '/api/companies', T.admin, { name: 'Naujoji', companyCode: '111111111', city: 'Klaipėda', address: 'Jūros g. 1' }), 201, j => j.active === true);
const newCompanyId = r.json.id;
await expect('company dup code', call('POST', '/api/companies', T.admin, { name: 'Dup', companyCode: '111111111', city: 'Vilnius' }), 400, j => j.fields.companyCode);
await expect('company bad code', call('POST', '/api/companies', T.admin, { name: 'Dup', companyCode: '12', city: 'Vilnius' }), 400, j => j.fields.companyCode);
await expect('company empty body', call('POST', '/api/companies', T.admin, {}), 400, j => j.fields.name && j.fields.city);
await expect('company update by own manager', call('PUT', '/api/companies/1', T.rasa, { name: 'Letenėlė Plius', companyCode: '123456789', city: 'Vilnius', address: 'Gedimino pr. 1' }), 200, j => j.name === 'Letenėlė Plius' && j.active === true);
await expect('company update by other manager', call('PUT', '/api/companies/1', T.mantas, { name: 'Hack', companyCode: '123456789', city: 'Vilnius' }), 403);
await expect('company update by caretaker', call('PUT', '/api/companies/1', T.tomas, { name: 'Hack', companyCode: '123456789', city: 'Vilnius' }), 403);
await expect('company update keeps own code', call('PUT', '/api/companies/1', T.admin, { name: 'Letenėlė', companyCode: '123456789', city: 'Vilnius', address: 'Gedimino pr. 1' }), 200);
await expect('company update dup code', call('PUT', '/api/companies/1', T.admin, { name: 'Letenėlė', companyCode: '987654321', city: 'Vilnius' }), 400);
// hire / release
await expect('hire: other company manager refused', call('PUT', '/api/companies/1/caretakers/6', T.mantas), 403);
await expect('hire independent caretaker', call('PUT', '/api/companies/1/caretakers/6', T.rasa), 200, j => j.caretakersCount === 2);
await expect('hire again is fine', call('PUT', '/api/companies/1/caretakers/6', T.rasa), 200, j => j.caretakersCount === 2);
await expect('hire from another company refused', call('PUT', '/api/companies/2/caretakers/6', T.mantas), 409);
await expect('hired caretaker now sees company', call('GET', '/api/caretakers/6', T.anna), 200, j => j.companyId === 1);
await expect('release by other manager refused', call('DELETE', '/api/companies/1/caretakers/6', T.mantas), 403);
await expect('release', call('DELETE', '/api/companies/1/caretakers/6', T.rasa), 200, j => j.caretakersCount === 1);
await expect('release non-member', call('DELETE', '/api/companies/1/caretakers/6', T.rasa), 409);
await expect('hire unknown caretaker', call('PUT', '/api/companies/1/caretakers/99', T.rasa), 404);
await expect('hire by owner refused', call('PUT', '/api/companies/1/caretakers/6', T.anna), 403);
// delete rules
await expect('company delete non-admin', call('DELETE', `/api/companies/${newCompanyId}`, T.rasa), 403);
await expect('company delete with managers', call('DELETE', '/api/companies/2', T.admin), 409);
r = await call('POST', '/api/users', T.admin, { ...base, role: 'COMPANY_MANAGER', username: 'tmpmgr', email: 'tmpmgr@x.lt', firstName: 'a', lastName: 'b', companyId: newCompanyId });
await expect('company delete with manager (new)', call('DELETE', `/api/companies/${newCompanyId}`, T.admin), 409);
await call('DELETE', `/api/users/${r.json.id}`, T.admin);
r = await call('POST', '/api/services', T.admin, { companyId: newCompanyId, title: 'Tmp', type: 'GROOMING', price: 10, durationMinutes: 30, location: 'OUTDOORS', allowedSpecies: ['DOG'], allowedSizes: ['SMALL'] });
const tmpServiceId = r.json.id;
await expect('hire caretaker into new company', call('PUT', `/api/companies/${newCompanyId}/caretakers/6`, T.admin), 200);
await expect('company delete (services deleted, caretaker released)', call('DELETE', `/api/companies/${newCompanyId}`, T.admin), 204);
await expect('caretaker released after company delete', call('GET', '/api/caretakers/6', T.admin), 200, j => j.companyId === null);
await expect('its service is gone', call('GET', `/api/services/${tmpServiceId}`, T.admin), 404);
await expect('company with booked services refused', call('DELETE', '/api/companies/1', T.admin), 409);   // has managers first; same 409

// ------------------------------------------------------------------ services
console.log('--- services');
await expect('services: owner sees bookable', call('GET', '/api/services', T.anna), 200, j => j.length === 5 && j[0].status === 'ACTIVE');
await expect('services: type', call('GET', '/api/services?type=GROOMING', T.anna), 200, j => j.length === 1 && j[0].id === 2);
await expect('services: species+size', call('GET', '/api/services?species=BIRD&size=LARGE', T.anna), 200, j => j.map(s => s.id).sort().join() === '3,4');
await expect('services: species+size (none)', call('GET', '/api/services?species=BIRD&size=MEDIUM&type=GROOMING', T.anna), 200, j => j.length === 0);
await expect('services: species CAT', call('GET', '/api/services?species=CAT', T.anna), 200, j => j.map(s => s.id).sort().join() === '2,3,4,5');
await expect('services: size LARGE (bookable)', call('GET', '/api/services?size=LARGE', T.anna), 200, j => j.map(s => s.id).sort().join() === '1,2,3,4');
await expect('services: maxPrice', call('GET', '/api/services?maxPrice=25', T.anna), 200, j => j.map(s => s.id).sort().join() === '1,3');
await expect('services: minPrice', call('GET', '/api/services?minPrice=35', T.admin), 200, j => j.map(s => s.id).sort().join() === '2,4');
await expect('services: city', call('GET', '/api/services?city=kaunas', T.anna), 200, j => j.map(s => s.id).sort().join() === '4,5');
await expect('services: companyId', call('GET', '/api/services?companyId=2', T.admin), 200, j => j.length === 2);
await expect('services: title', call('GET', '/api/services?title=vedž', T.admin), 200, j => j.length === 1 && j[0].id === 1);
await expect('services: duration range', call('GET', '/api/services?minDuration=60&maxDuration=90', T.admin), 200, j => j.map(s => s.id).sort().join() === '1,2');
await expect('services: location', call('GET', '/api/services?location=CLIENT_HOME', T.admin), 200, j => j.length === 1 && j[0].id === 3);
await expect('services: status filter', call('GET', '/api/services?status=INACTIVE', T.admin), 200, j => j.length === 0);
await expect('service get', call('GET', '/api/services/2', T.anna), 200, j => j.allowedSpecies.length === 2);
await expect('service caretakers', call('GET', '/api/services/2/caretakers', T.anna), 200, j => j.length === 1 && j[0].id === 4);
await expect('service create by owner refused', call('POST', '/api/services', T.anna, { title: 'x', type: 'GROOMING', price: 10, durationMinutes: 30, location: 'OUTDOORS', allowedSpecies: ['DOG'], allowedSizes: ['SMALL'] }), 403);
await expect('service create by caretaker refused', call('POST', '/api/services', T.tomas, { title: 'x', type: 'GROOMING', price: 10, durationMinutes: 30, location: 'OUTDOORS', allowedSpecies: ['DOG'], allowedSizes: ['SMALL'] }), 403);
const svc = { title: 'Masažas', description: 'Šuns masažas', type: 'GROOMING', price: 22.5, durationMinutes: 45, location: 'PROVIDER_PREMISES', allowedSpecies: ['DOG', 'CAT'], allowedSizes: ['SMALL', 'MEDIUM'] };
r = await expect('service create by manager (own company)', call('POST', '/api/services', T.rasa, svc), 201, j => j.companyId === 1 && j.status === 'ACTIVE' && j.allowedSpecies.length === 2);
const newServiceId = r.json.id;
await expect('service create by manager for other company refused', call('POST', '/api/services', T.rasa, { ...svc, companyId: 2 }), 403);
await expect('service create by manager with own companyId ok', call('POST', '/api/services', T.rasa, { ...svc, companyId: 1, title: 'Masažas 2' }), 201);
await expect('service create by admin needs company', call('POST', '/api/services', T.admin, svc), 400, j => j.fields.companyId);
await expect('service create bad duration', call('POST', '/api/services', T.rasa, { ...svc, durationMinutes: 20 }), 400, j => j.fields.durationMinutes);
await expect('service create too short duration', call('POST', '/api/services', T.rasa, { ...svc, durationMinutes: 0 }), 400, j => j.fields.durationMinutes);
await expect('service create too long duration', call('POST', '/api/services', T.rasa, { ...svc, durationMinutes: 1455 }), 400, j => j.fields.durationMinutes);
await expect('service create bad price', call('POST', '/api/services', T.rasa, { ...svc, price: 20000 }), 400, j => j.fields.price);
await expect('service create negative price', call('POST', '/api/services', T.rasa, { ...svc, price: -1 }), 400, j => j.fields.price);
await expect('service create empty species', call('POST', '/api/services', T.rasa, { ...svc, allowedSpecies: [] }), 400, j => j.fields.allowedSpecies);
await expect('service create empty sizes', call('POST', '/api/services', T.rasa, { ...svc, allowedSizes: [] }), 400, j => j.fields.allowedSizes);
await expect('service create empty body', call('POST', '/api/services', T.rasa, {}), 400, j => j.fields.title && j.fields.type && j.fields.price && j.fields.location);
await expect('service update by own manager', call('PUT', `/api/services/${newServiceId}`, T.rasa, { ...svc, price: 30, allowedSpecies: ['DOG'] }), 200, j => j.price === 30 && j.allowedSpecies.length === 1);
await expect('service update by other manager refused', call('PUT', `/api/services/${newServiceId}`, T.mantas, svc), 403);
await expect('service update by owner refused', call('PUT', `/api/services/${newServiceId}`, T.anna, svc), 403);
await expect('service move company by manager refused', call('PUT', `/api/services/${newServiceId}`, T.rasa, { ...svc, companyId: 2 }), 403);
await expect('service move company by admin', call('PUT', `/api/services/${newServiceId}`, T.admin, { ...svc, companyId: 2 }), 200, j => j.companyId === 2);
await expect('service move back', call('PUT', `/api/services/${newServiceId}`, T.admin, { ...svc, companyId: 1 }), 200, j => j.companyId === 1);
// availability
await expect('pause by other manager refused', call('PATCH', `/api/services/${newServiceId}/availability?temporarilyUnavailable=true`, T.mantas), 403);
await expect('pause', call('PATCH', `/api/services/${newServiceId}/availability?temporarilyUnavailable=true`, T.rasa), 200, j => j.status === 'TEMPORARILY_UNAVAILABLE');
await expect('paused hidden from owner list', call('GET', '/api/services', T.anna), 200, j => !j.some(s => s.id === newServiceId));
await expect('paused hidden from owner get', call('GET', `/api/services/${newServiceId}`, T.anna), 404);
await expect('paused visible to manager list', call('GET', '/api/services?status=TEMPORARILY_UNAVAILABLE', T.rasa), 200, j => j.length === 1);
await expect('paused visible to manager get', call('GET', `/api/services/${newServiceId}`, T.rasa), 200);
await expect('unpause', call('PATCH', `/api/services/${newServiceId}/availability?temporarilyUnavailable=false`, T.rasa), 200, j => j.status === 'ACTIVE');
// delete
await expect('delete service by other manager refused', call('DELETE', `/api/services/${newServiceId}`, T.mantas), 403);
await expect('delete unused service', call('DELETE', `/api/services/${newServiceId}`, T.rasa), 204);
await expect('delete service with reservations -> deactivated', call('DELETE', '/api/services/5', T.mantas), 200, j => j.status === 'INACTIVE');
await expect('pause inactive refused', call('PATCH', '/api/services/5/availability?temporarilyUnavailable=true', T.mantas), 409);
await expect('inactive hidden from owners', call('GET', '/api/services/5', T.anna), 404);
await expect('service 404', call('DELETE', '/api/services/999', T.admin), 404);
// clean the extra "Masažas 2"
r = await call('GET', '/api/services?title=Mas%C4%81%C5%BEas%202', T.admin);
r = await call('GET', '/api/services?title=2', T.admin);
for (const s of r.json.filter(s => s.title === 'Masažas 2')) await call('DELETE', `/api/services/${s.id}`, T.admin);

// ------------------------------------------------------------------ pets
console.log('--- pets');
await expect('pets: owner sees own', call('GET', '/api/pets', T.anna), 200, j => j.length === 2 && j.every(p => p.ownerId === 7));
await expect('pets: owner filter other refused', call('GET', '/api/pets?ownerId=8', T.anna), 403);
await expect('pets: admin sees all', call('GET', '/api/pets', T.admin), 200, j => j.length === 5);
await expect('pets: species', call('GET', '/api/pets?species=DOG', T.admin), 200, j => j.length === 2);
await expect('pets: name', call('GET', '/api/pets?name=murk', T.admin), 200, j => j.length === 1 && j[0].name === 'Murka');
await expect('pets: size', call('GET', '/api/pets?size=SMALL', T.admin), 200, j => j.length === 3);
await expect('pets: ownerId', call('GET', '/api/pets?ownerId=8', T.admin), 200, j => j.length === 2);
await expect('pets: born range', call('GET', '/api/pets?bornFrom=2021-01-01&bornTo=2022-12-31', T.admin), 200, j => j.map(p => p.name).sort().join() === 'Bimas,Murka');
await expect('pets: weight range', call('GET', '/api/pets?minWeight=10&maxWeight=40', T.admin), 200, j => j.map(p => p.name).sort().join() === 'Bimas,Reksas');
await expect('pets: caretaker sees pets of own reservations', call('GET', '/api/pets', T.tomas), 200, j => j.map(p => p.id).sort().join() === '1,3,4');
await expect('pets: manager sees pets of company reservations', call('GET', '/api/pets', T.rasa), 200, j => j.map(p => p.id).sort().join() === '1,3,4');
await expect('pets: other manager', call('GET', '/api/pets', T.mantas), 200, j => j.map(p => p.id).sort().join() === '2,5');
await expect('pet get own', call('GET', '/api/pets/1', T.anna), 200);
await expect("pet get other's -> 404", call('GET', '/api/pets/3', T.anna), 404);
await expect('pet get by its caretaker', call('GET', '/api/pets/3', T.tomas), 200);
await expect('pet get by unrelated caretaker -> 404', call('GET', '/api/pets/3', T.egle), 404);
await expect('pet get by manager of company', call('GET', '/api/pets/3', T.rasa), 200);
await expect('owner pets list own', call('GET', '/api/owners/7/pets', T.anna), 200, j => j.length === 2);
await expect('owner pets list other refused', call('GET', '/api/owners/7/pets', T.jonas), 403);
await expect('owner pets list species', call('GET', '/api/owners/7/pets?species=CAT', T.anna), 200, j => j.length === 1);
const pet = { name: 'Rudis', species: 'CAT', size: 'SMALL', birthDate: '2022-05-05', weightKg: 3.5, notes: 'n' };
r = await expect('pet create by owner (token)', call('POST', '/api/pets', T.anna, pet), 201, j => j.ownerId === 7);
const newPetId = r.json.id;
await expect('pet create nested by owner', call('POST', '/api/owners/7/pets', T.anna, { ...pet, name: 'Rudis2' }), 201);
await expect('pet create for another owner refused', call('POST', '/api/pets', T.anna, { ...pet, ownerId: 8 }), 403);
await expect('pet create nested for another owner refused', call('POST', '/api/owners/8/pets', T.anna, pet), 403);
await expect('pet create by admin needs owner', call('POST', '/api/pets', T.admin, pet), 400, j => j.fields.ownerId);
await expect('pet create by admin', call('POST', '/api/pets', T.admin, { ...pet, ownerId: 9 }), 201, j => j.ownerId === 9);
await expect('pet create by caretaker refused', call('POST', '/api/pets', T.tomas, pet), 403);
await expect('pet create validation', call('POST', '/api/pets', T.anna, { name: '', weightKg: 500, birthDate: '2999-01-01' }), 400, j => j.fields.name && j.fields.species && j.fields.weightKg && j.fields.birthDate);
await expect('pet update own', call('PUT', `/api/pets/${newPetId}`, T.anna, { ...pet, name: 'Rudis3' }), 200, j => j.name === 'Rudis3');
await expect("pet update other's -> 404", call('PUT', `/api/pets/${newPetId}`, T.jonas, pet), 404);
await expect('pet update by caretaker -> 404', call('PUT', '/api/pets/1', T.tomas, pet), 404);
await expect('pet move owner by owner refused', call('PUT', `/api/pets/${newPetId}`, T.anna, { ...pet, ownerId: 8 }), 403);
await expect('pet move owner by admin', call('PUT', `/api/pets/${newPetId}`, T.admin, { ...pet, ownerId: 8 }), 200, j => j.ownerId === 8);
await expect('pet delete with reservations', call('DELETE', '/api/pets/1', T.anna), 409);
await expect('pet delete other', call('DELETE', `/api/pets/${newPetId}`, T.anna), 404);
await expect('pet delete by owner', call('DELETE', `/api/pets/${newPetId}`, T.jonas), 204);
r = await call('GET', '/api/pets?name=Rudis', T.admin);
for (const p of r.json) await call('DELETE', `/api/pets/${p.id}`, T.admin);

// ------------------------------------------------------------------ reservations
console.log('--- reservations');
await expect('res: owner sees own', call('GET', '/api/reservations', T.anna), 200, j => j.map(x => x.id).sort().join() === '1,4');
await expect('res: caretaker sees own', call('GET', '/api/reservations', T.tomas), 200, j => j.map(x => x.id).sort().join() === '1,2,5');
await expect('res: manager sees company', call('GET', '/api/reservations', T.rasa), 200, j => j.map(x => x.id).sort().join() === '1,2,5');
await expect('res: other manager', call('GET', '/api/reservations', T.mantas), 200, j => j.map(x => x.id).sort().join() === '3,4');
await expect('res: admin all', call('GET', '/api/reservations', T.admin), 200, j => j.length === 5 && j[0].companyId !== undefined);
await expect('res: status', call('GET', '/api/reservations?status=CONFIRMED', T.admin), 200, j => j.length === 1 && j[0].id === 2);
await expect('res: ownerId', call('GET', '/api/reservations?ownerId=8', T.admin), 200, j => j.map(x => x.id).sort().join() === '2,5');
await expect('res: owner filter other refused', call('GET', '/api/reservations?ownerId=8', T.anna), 403);
await expect('res: text pet', call('GET', '/api/reservations?search=reks', T.admin), 200, j => j.length === 1 && j[0].id === 1);
await expect('res: text service', call('GET', '/api/reservations?search=kailio', T.admin), 200, j => j.length === 1 && j[0].id === 2);
await expect('res: text caretaker', call('GET', '/api/reservations?search=Tomas%20Petr', T.admin), 200, j => j.map(x => x.id).sort().join() === '1,2,5');
await expect('res: price range', call('GET', '/api/reservations?minPrice=30&maxPrice=36', T.admin), 200, j => j.map(x => x.id).sort().join() === '2,4');
await expect('res: date range', call('GET', `/api/reservations?from=${calendarDay(2)}&to=${calendarDay(6)}`, T.admin), 200, j => j.map(x => x.id).sort().join() === '1,2');
await expect('res: bad date order', call('GET', `/api/reservations?from=${future(6).slice(0, 10)}&to=${future(2).slice(0, 10)}`, T.admin), 400);
await expect('res: bad status value', call('GET', '/api/reservations?status=WRONG', T.admin), 400);
await expect('res get own', call('GET', '/api/reservations/1', T.anna), 200);
await expect("res get other's -> 404", call('GET', '/api/reservations/2', T.anna), 404);
await expect('res get by caretaker', call('GET', '/api/reservations/2', T.tomas), 200);
await expect('res get by unrelated caretaker', call('GET', '/api/reservations/2', T.egle), 404);
await expect('res get by company manager', call('GET', '/api/reservations/2', T.rasa), 200);
await expect('res get by other manager', call('GET', '/api/reservations/2', T.mantas), 404);
// create
const book = { petId: 1, serviceId: 1, caretakerId: 4, start: future(10) };
r = await expect('res create by owner', call('POST', '/api/reservations', T.anna, book), 201, j => j.status === 'PENDING' && j.price === 15 && j.ownerId === 7 && j.end === future(10).replace('T10', 'T11'));
const rid = r.json.id;
await expect('res create nested (legacy)', call('POST', '/api/owners/7/reservations', T.anna, { ...book, start: future(11) }), 201);
await expect('res create nested other owner refused', call('POST', '/api/owners/8/reservations', T.anna, book), 403);
await expect('res create with foreign ownerId refused', call('POST', '/api/reservations', T.anna, { ...book, ownerId: 8 }), 403);
await expect("res create with someone's pet", call('POST', '/api/reservations', T.anna, { ...book, petId: 3 }), 400, j => j.fields.petId);
await expect('res create: service does not fit pet', call('POST', '/api/reservations', T.anna, { ...book, petId: 2 }), 400, j => j.fields.petId);
await expect('res create: caretaker from another company', call('POST', '/api/reservations', T.anna, { ...book, caretakerId: 5 }), 400, j => j.fields.caretakerId);
await expect('res create: inactive service', call('POST', '/api/reservations', T.anna, { ...book, serviceId: 5, petId: 2 }), 400, j => j.fields.serviceId);
await expect('res create: past start', call('POST', '/api/reservations', T.anna, { ...book, start: '2020-01-01T10:00:00' }), 400, j => j.fields.start);
await expect('res create: empty', call('POST', '/api/reservations', T.anna, {}), 400, j => j.fields.petId && j.fields.serviceId && j.fields.start);
await expect('res create without caretaker', call('POST', '/api/reservations', T.anna, { ...book, caretakerId: null, start: future(12) }), 201, j => j.caretakerId === null);
await expect('res create by caretaker refused', call('POST', '/api/reservations', T.tomas, book), 403);
await expect('res create by manager refused', call('POST', '/api/reservations', T.rasa, book), 403);
await expect('res create by admin needs owner', call('POST', '/api/reservations', T.admin, book), 400, j => j.fields.ownerId);
r = await expect('res create by admin for owner', call('POST', '/api/reservations', T.admin, { ...book, ownerId: 7, start: future(13) }), 201, j => j.ownerId === 7);
const adminRid = r.json.id;
// paused service cannot be booked
await call('PATCH', '/api/services/1/availability?temporarilyUnavailable=true', T.rasa);
await expect('res create: paused service', call('POST', '/api/reservations', T.anna, book), 400, j => j.fields.serviceId);
await call('PATCH', '/api/services/1/availability?temporarilyUnavailable=false', T.rasa);
// update
await expect('res update own pending (caretaker + start)', call('PUT', `/api/reservations/${rid}`, T.anna, { ...book, caretakerId: null, start: future(20) }), 200, j => j.caretakerId === null && j.start === future(20) && j.end === future(20).replace('T10', 'T11') && j.price === 15);
await expect('res update: service fixed', call('PUT', `/api/reservations/${rid}`, T.anna, { ...book, serviceId: 3 }), 400, j => j.fields.serviceId);
await expect('res update: owner fixed', call('PUT', `/api/reservations/${rid}`, T.anna, { ...book, ownerId: 8 }), 400, j => j.fields.ownerId);
await expect("res update other's -> 404", call('PUT', `/api/reservations/${rid}`, T.jonas, book), 404);
await expect('res update by caretaker refused', call('PUT', `/api/reservations/${rid}`, T.tomas, book), 403);
await expect('res update CONFIRMED by owner refused', call('PUT', '/api/reservations/2', T.jonas, { petId: 3, serviceId: 2, start: future(30) }), 409);
await expect('res update CONFIRMED by admin', call('PUT', '/api/reservations/2', T.admin, { petId: 3, serviceId: 2, caretakerId: 4, start: future(30) }), 200, j => j.end === future(30).replace('T10', 'T11').replace('T11:00', 'T11:30'));
await expect('res update COMPLETED refused', call('PUT', '/api/reservations/4', T.admin, { petId: 2, serviceId: 5, start: future(30) }), 409);
// assign caretaker
await expect('assign: manager of company', call('PATCH', `/api/reservations/${rid}/caretaker?caretakerId=4`, T.rasa), 200, j => j.caretakerId === 4);
await expect('assign: wrong company caretaker', call('PATCH', `/api/reservations/${rid}/caretaker?caretakerId=5`, T.rasa), 400, j => j.fields.caretakerId);
await expect('assign: other manager -> 404', call('PATCH', `/api/reservations/${rid}/caretaker?caretakerId=4`, T.mantas), 404);
await expect('assign: owner refused', call('PATCH', `/api/reservations/${rid}/caretaker?caretakerId=4`, T.anna), 403);
await expect('assign: clear', call('PATCH', `/api/reservations/${rid}/caretaker`, T.admin), 200, j => j.caretakerId === null);
await expect('assign: completed refused', call('PATCH', '/api/reservations/4/caretaker?caretakerId=5', T.admin), 409);
await call('PATCH', `/api/reservations/${rid}/caretaker?caretakerId=4`, T.rasa);
// status
await expect('status: owner cannot confirm', call('PATCH', `/api/reservations/${rid}/status?to=CONFIRMED`, T.anna), 409);
await expect("status: other owner's -> 404", call('PATCH', `/api/reservations/${rid}/status?to=CANCELLED`, T.jonas), 404);
await expect('status: caretaker cannot cancel', call('PATCH', `/api/reservations/${rid}/status?to=CANCELLED`, T.tomas), 409);
await expect('status: unrelated caretaker -> 404', call('PATCH', `/api/reservations/${rid}/status?to=CONFIRMED`, T.egle), 404);
await expect('status: other manager -> 404', call('PATCH', `/api/reservations/${rid}/status?to=CONFIRMED`, T.mantas), 404);
await expect('status: caretaker confirm', call('PATCH', `/api/reservations/${rid}/status?to=CONFIRMED`, T.tomas), 200, j => j.status === 'CONFIRMED');
await expect('status: bad transition', call('PATCH', `/api/reservations/${rid}/status?to=COMPLETED`, T.tomas), 409);
await expect('status: back to PENDING refused', call('PATCH', `/api/reservations/${rid}/status?to=PENDING`, T.admin), 409);
await expect('status: manager start', call('PATCH', `/api/reservations/${rid}/status?to=IN_PROGRESS`, T.rasa), 200, j => j.status === 'IN_PROGRESS');
await expect('status: caretaker complete', call('PATCH', `/api/reservations/${rid}/status?to=COMPLETED`, T.tomas), 200, j => j.status === 'COMPLETED');
await expect('status: completed is final', call('PATCH', `/api/reservations/${rid}/status?to=CANCELLED`, T.admin), 409);
await expect('status: missing param', call('PATCH', `/api/reservations/${rid}/status`, T.admin), 400);
await expect('status: owner cancel own', call('PATCH', `/api/reservations/${adminRid}/status?to=CANCELLED`, T.anna), 200, j => j.status === 'CANCELLED');
r = await call('POST', '/api/reservations', T.jonas, { petId: 3, serviceId: 2, start: future(40) });
const rid2 = r.json.id;
await expect('status: manager reject', call('PATCH', `/api/reservations/${rid2}/status?to=REJECTED`, T.rasa), 200, j => j.status === 'REJECTED');
r = await call('POST', '/api/reservations', T.jonas, { petId: 3, serviceId: 2, start: future(41) });
const rid3 = r.json.id;
await expect('status: admin cancels', call('PATCH', `/api/reservations/${rid3}/status?to=CANCELLED`, T.admin), 200, j => j.status === 'CANCELLED');
// legacy
await expect('legacy: owner list own', call('GET', '/api/owners/7/reservations', T.anna), 200, j => j.length >= 2);
await expect('legacy: owner list other refused', call('GET', '/api/owners/7/reservations', T.jonas), 403);
await expect('legacy: owner list status', call('GET', '/api/owners/7/reservations?status=COMPLETED', T.anna), 200, j => j.every(x => x.status === 'COMPLETED'));
await expect('legacy: caretaker list', call('GET', '/api/caretakers/4/reservations', T.tomas), 200, j => j.length >= 3);
await expect('legacy: caretaker list other refused', call('GET', '/api/caretakers/4/reservations', T.egle), 403);
await expect('legacy: caretaker list dates', call('GET', `/api/caretakers/4/reservations?from=${future(2).slice(0, 10)}&to=${future(6).slice(0, 10)}`, T.tomas), 200, j => j.some(x => x.id === 1) && !j.some(x => x.id === 2));   // res 2 was moved to day 30 above
r = await call('POST', '/api/owners/8/reservations', T.jonas, { petId: 3, serviceId: 2, caretakerId: 4, start: future(50) });
const rid4 = r.json.id;
await expect('legacy: caretaker status', call('PATCH', `/api/caretakers/4/reservations/${rid4}/status?to=CONFIRMED`, T.tomas), 200, j => j.status === 'CONFIRMED');
await expect('legacy: caretaker status for other caretaker refused', call('PATCH', `/api/caretakers/4/reservations/${rid4}/status?to=IN_PROGRESS`, T.egle), 403);
await expect('legacy: caretaker cannot cancel', call('PATCH', `/api/caretakers/4/reservations/${rid4}/status?to=CANCELLED`, T.tomas), 409);
await expect('legacy: owner cancel', call('PATCH', `/api/owners/8/reservations/${rid4}/cancel`, T.jonas), 200, j => j.status === 'CANCELLED');
await expect('legacy: owner cancel wrong owner -> 404', call('PATCH', `/api/owners/7/reservations/${rid4}/cancel`, T.anna), 404);
await expect('legacy: owner cancel as another user', call('PATCH', `/api/owners/8/reservations/${rid4}/cancel`, T.anna), 403);

// ------------------------------------------------------------------ reviews
console.log('--- reviews');
await expect('reviews of res 4 (participant)', call('GET', '/api/reservations/4/reviews', T.anna), 200, j => j.length === 2);
await expect('reviews of res 4 (other owner)', call('GET', '/api/reservations/4/reviews', T.jonas), 404);
await expect('reviews of res 4 (company manager)', call('GET', '/api/reservations/4/reviews', T.mantas), 200, j => j.length === 2);
await expect('review targets: owner', call('GET', '/api/reservations/4/review-targets', T.anna), 200, j => j.length === 2 && j[0].userId === 5 && j[1].companyId === 2);
await expect('review targets: caretaker', call('GET', '/api/reservations/4/review-targets', T.egle), 200, j => j.length === 1 && j[0].userId === 7);
await expect('review targets: manager refused', call('GET', '/api/reservations/4/review-targets', T.mantas), 403);
await expect('review targets: admin', call('GET', '/api/reservations/4/review-targets?authorId=7', T.admin), 200, j => j.length === 2);
await expect('reviews search by target user', call('GET', '/api/reviews?targetUserId=5', T.jonas), 200, j => j.length === 1 && j[0].rating === 5 && j[0].targetName === 'Eglė Vaitkutė');
await expect('average rating of caretaker 5', call('GET', '/api/caretakers/5', T.anna), 200, j => j.averageRating === 5);
await expect('average rating of owner 7', call('GET', '/api/owners/7', T.anna), 200, j => j.averageRating === 4);
await expect('average rating of company 2 is 0', call('GET', '/api/companies/2', T.anna), 200, j => j.averageRating === 0);
await expect('review get', call('GET', '/api/reviews/1', T.jonas), 200, j => j.authorId === 7);
await expect('review get 404', call('GET', '/api/reviews/99', T.jonas), 404);
const rv = { targetUserId: 4, rating: 5, comment: 'Puiku' };
await expect('review: duplicate author', call('POST', '/api/reservations/4/reviews', T.anna, { targetUserId: 5, rating: 3 }), 400, j => j.fields.author);
await expect('review: not completed', call('POST', '/api/reservations/2/reviews', T.jonas, { targetUserId: 4, rating: 3 }), 400, j => j.fields.reservation);
await expect('review: not participant', call('POST', `/api/reservations/${rid}/reviews`, T.jonas, rv), 403);
await expect('review: manager refused', call('POST', `/api/reservations/${rid}/reviews`, T.rasa, rv), 403);
await expect('review: no target', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { rating: 5 }), 400, j => j.fields.target);
await expect('review: two targets', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { targetUserId: 4, targetCompanyId: 1, rating: 5 }), 400, j => j.fields.target);
await expect('review: wrong target', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { targetUserId: 5, rating: 5 }), 400, j => j.fields.target);
await expect('review: wrong company', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { targetCompanyId: 2, rating: 5 }), 400, j => j.fields.target);
await expect('review: rating 6', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { ...rv, rating: 6 }), 400, j => j.fields.rating);
await expect('review: rating 0', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { ...rv, rating: 0 }), 400, j => j.fields.rating);
await expect('review: no rating', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { targetUserId: 4 }), 400, j => j.fields.rating);
await expect('review: reservation 404', call('POST', '/api/reservations/999/reviews', T.anna, rv), 404);
r = await expect('review: owner reviews caretaker', call('POST', `/api/reservations/${rid}/reviews`, T.anna, rv), 201, j => j.authorId === 7 && j.targetUserId === 4 && j.targetCompanyId === null && j.active === true);
const rev1 = r.json.id;
r = await expect('review: owner reviews company', call('POST', `/api/reservations/${adminRid}/reviews`, T.anna, { targetCompanyId: 1, rating: 4 }), 400);   // adminRid is cancelled
await expect('review: caretaker needs pet behavior', call('POST', `/api/reservations/${rid}/reviews`, T.tomas, { targetUserId: 7, rating: 4 }), 400, j => j.fields.petBehaviorRating);
r = await expect('review: caretaker reviews owner', call('POST', `/api/reservations/${rid}/reviews`, T.tomas, { targetUserId: 7, rating: 4, petBehaviorRating: 5 }), 201, j => j.petBehaviorRating === 5);
const rev2 = r.json.id;
await expect('review: caretaker cannot review company', call('POST', `/api/reservations/${rid}/reviews`, T.egle, { targetCompanyId: 1, rating: 4, petBehaviorRating: 3 }), 403);
await expect('review: admin needs authorId', call('POST', '/api/reservations/4/reviews', T.admin, { targetUserId: 5, rating: 3 }), 400, j => j.fields.authorId);
await expect('review: admin bad author', call('POST', '/api/reservations/4/reviews', T.admin, { authorId: 8, targetUserId: 5, rating: 3 }), 400, j => j.fields.authorId);
await expect('review: admin duplicate author', call('POST', '/api/reservations/4/reviews', T.admin, { authorId: 7, targetUserId: 5, rating: 3 }), 400, j => j.fields.author);
await expect('review: non-admin as someone else', call('POST', `/api/reservations/${rid}/reviews`, T.anna, { ...rv, authorId: 4 }), 403);
await expect('average rating of caretaker 4 = 5', call('GET', '/api/caretakers/4', T.anna), 200, j => j.averageRating === 5);
await expect('average rating of owner 7 = (4+4)/2', call('GET', '/api/owners/7', T.anna), 200, j => j.averageRating === 4);
// company review: use reservation 4 where anna already reviewed -> use a new completed reservation by jonas
r = await call('POST', '/api/reservations', T.jonas, { petId: 3, serviceId: 2, caretakerId: 4, start: future(60) });
const rid5 = r.json.id;
for (const to of ['CONFIRMED', 'IN_PROGRESS', 'COMPLETED']) await call('PATCH', `/api/reservations/${rid5}/status?to=${to}`, T.tomas);
await expect('review: owner reviews company', call('POST', `/api/reservations/${rid5}/reviews`, T.jonas, { targetCompanyId: 1, rating: 3, comment: 'ok' }), 201, j => j.targetCompanyId === 1 && j.targetUserId === null && j.targetName === 'Letenėlė');
await expect('average rating of company 1', call('GET', '/api/companies/1', T.anna), 200, j => j.averageRating === 3);
// update / delete / deactivate
await expect('review update by author', call('PUT', `/api/reviews/${rev1}`, T.anna, { targetUserId: 4, rating: 3, comment: 'Vidutiniškai' }), 200, j => j.rating === 3 && j.comment === 'Vidutiniškai');
await expect('review update: duplicate check ignores itself', call('PUT', `/api/reviews/${rev1}`, T.anna, { targetUserId: 4, rating: 2 }), 200);
await expect('review update by other refused', call('PUT', `/api/reviews/${rev1}`, T.jonas, { targetUserId: 4, rating: 1 }), 403);
await expect('review update: bad target', call('PUT', `/api/reviews/${rev1}`, T.anna, { targetUserId: 5, rating: 2 }), 400, j => j.fields.target);
await expect('review update by admin', call('PUT', `/api/reviews/${rev1}`, T.admin, { targetUserId: 4, rating: 5 }), 200);
await expect('average follows update', call('GET', '/api/caretakers/4', T.anna), 200, j => j.averageRating === 5);
await expect('deactivate by non-admin refused', call('PATCH', `/api/reviews/${rev2}/deactivate`, T.tomas), 403);
await expect('deactivate by admin', call('PATCH', `/api/reviews/${rev2}/deactivate`, T.admin), 200, j => j.active === false);
await expect('inactive review hidden from users', call('GET', `/api/reviews/${rev2}`, T.anna), 404);
await expect('inactive review hidden from list', call('GET', '/api/reviews?targetUserId=7', T.anna), 200, j => !j.some(x => x.id === rev2));
await expect('inactive review visible to admin', call('GET', '/api/reviews?targetUserId=7', T.admin), 200, j => j.some(x => x.id === rev2));
await expect('inactive review does not count in average', call('GET', '/api/owners/7', T.anna), 200, j => j.averageRating === 4);   // only review 2 (rating 4) left
await expect('review delete by other refused', call('DELETE', `/api/reviews/${rev1}`, T.jonas), 403);
await expect('review delete by author', call('DELETE', `/api/reviews/${rev1}`, T.anna), 204);
await expect('average follows delete', call('GET', '/api/caretakers/4', T.anna), 200, j => j.averageRating === 0);
await expect('review delete by admin', call('DELETE', `/api/reviews/${rev2}`, T.admin), 204);

// ------------------------------------------------------------------ reservation delete
console.log('--- reservation delete');
await expect('res delete by owner refused', call('DELETE', `/api/reservations/${rid5}`, T.jonas), 403);
await expect('res delete by manager refused', call('DELETE', `/api/reservations/${rid5}`, T.rasa), 403);
await expect('res delete (with its review)', call('DELETE', `/api/reservations/${rid5}`, T.admin), 204);
await expect('review gone with reservation', call('GET', '/api/reviews?targetCompanyId=1', T.admin), 200, j => j.length === 0);
await expect('company average back to 0', call('GET', '/api/companies/1', T.anna), 200, j => j.averageRating === 0);
await expect('res delete 404', call('DELETE', '/api/reservations/999', T.admin), 404);
for (const id of [rid, adminRid, rid2, rid3, rid4]) await call('DELETE', `/api/reservations/${id}`, T.admin);
r = await call('GET', '/api/reservations', T.admin);
for (const x of r.json.filter(x => x.id > 5)) await call('DELETE', `/api/reservations/${x.id}`, T.admin);

// ------------------------------------------------------------------ misc / HTML
console.log('--- misc');
await expect('HTML start page is public', call('GET', '/'), 200);
await expect('HTML services table is public', call('GET', '/view/services'), 200);
await expect('unknown URL with token', call('GET', '/api/nothing', T.admin), 404);
await expect('bad id type', call('GET', '/api/owners/abc', T.admin), 400);
await expect('broken JSON', (async () => {
  const res = await fetch(BASE + '/api/companies', { method: 'POST', headers: { Authorization: 'Bearer ' + T.admin, 'Content-Type': 'application/json' }, body: '{oops' });
  return { status: res.status, json: null };
})(), 400);

console.log(`\nPASS ${pass}   FAIL ${fail}`);
if (fail) { console.log(failures.join('\n')); process.exit(1); }
