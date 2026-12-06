// Small helpers for the REST API tests (shared by apitest.mjs and apitest_new.mjs).
export const BASE = process.env.API_BASE || 'http://localhost:8080';
export const PW = 'Slaptazodis1';
let pass = 0, fail = 0;
const failures = [];

export async function call(method, path, token, body) {
  const headers = {};
  if (token) headers['Authorization'] = 'Bearer ' + token;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { json = text; }
  return { status: res.status, json, headers: res.headers };
}

// multipart/form-data with one "file" part
export async function upload(path, token, bytes, type, name = 'photo.jpg', partName = 'file') {
  const form = new FormData();
  if (bytes) form.append(partName, new Blob([bytes], { type }), name);
  const res = await fetch(BASE + path, { method: 'POST', headers: token ? { Authorization: 'Bearer ' + token } : {}, body: form });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { json = text; }
  return { status: res.status, json, headers: res.headers };
}

// Raw download (a picture)
export async function download(path, token) {
  const res = await fetch(BASE + path, { headers: token ? { Authorization: 'Bearer ' + token } : {} });
  const buffer = Buffer.from(await res.arrayBuffer());
  return { status: res.status, type: res.headers.get('content-type'), bytes: buffer };
}

export function check(name, cond, extra) {
  if (cond) { pass++; return; }
  fail++;
  const detail = extra ? JSON.stringify(extra).slice(0, 400) : '';
  failures.push(name + (detail ? '  -> ' + detail : ''));
  console.log('FAIL: ' + name, detail);
}

export async function expect(name, promise, status, test) {
  const r = await promise;
  const ok = r.status === status && (!test || test(r.json));
  check(name + ' [' + status + ']', ok, { got: r.status, body: r.json });
  return r;
}

export async function login(username, password) {
  return call('POST', '/api/auth/login', null, { username, password });
}

export async function loginAll() {
  const T = {};
  for (const [k, u, p] of [['admin', 'admin', 'admin123'], ['rasa', 'rasa', PW], ['mantas', 'mantas', PW],
    ['tomas', 'tomas', PW], ['egle', 'egle', PW], ['lukas', 'lukas', PW],
    ['anna', 'anna', PW], ['jonas', 'jonas', PW], ['greta', 'greta', PW]]) {
    const r = await login(u, p);
    check('login ' + u, r.status === 200 && r.json.token, r);
    T[k] = r.json && r.json.token;
  }
  return T;
}

const p2 = n => String(n).padStart(2, '0');
const fmtDate = d => `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}`;

// The n-th WORKING day (Mon-Fri) after today, as "2027-03-15T10:00:00"
export function future(days, hour = 10, minute = 0) {
  const d = new Date();
  for (let left = days; left > 0;) { d.setDate(d.getDate() + 1); if (d.getDay() !== 0 && d.getDay() !== 6) left--; }
  return `${fmtDate(d)}T${p2(hour)}:${p2(minute)}:00`;
}
export const workDay = (days) => future(days).slice(0, 10);

// The first Saturday in the future
export function nextSaturday() {
  const d = new Date();
  do { d.setDate(d.getDate() + 1); } while (d.getDay() !== 6);
  return fmtDate(d);
}

// The first Monday at least n days away (a fixed weekday, for work-hours tests)
export function nextMonday(minDays = 7) {
  const d = new Date(Date.now() + minDays * 86400000);
  while (d.getDay() !== 1) d.setDate(d.getDate() + 1);
  return fmtDate(d);
}

export function finish() {
  console.log(`\nPASS ${pass}   FAIL ${fail}`);
  if (fail) { console.log(failures.join('\n')); process.exit(1); }
}

// Minimal real pictures (only the first bytes matter to the server)
export const JPEG = Buffer.concat([Buffer.from([0xFF, 0xD8, 0xFF, 0xE0, 0, 16, 0x4A, 0x46, 0x49, 0x46, 0]), Buffer.alloc(200, 1)]);
export const PNG = Buffer.concat([Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]), Buffer.alloc(200, 2)]);
