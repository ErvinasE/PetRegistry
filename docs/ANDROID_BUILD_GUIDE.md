# Android build guide (for the next Claude conversation)

**Read this first, Claude.** This file is the plan for building the **Android app** of Pet Registry, and the list of
work that must happen **outside** Android (database, REST, desktop) so that every requirement is covered.
Written 2026-12-06, after the REST API got login, roles and all desktop capabilities.
**Updated 2026-12-06 (later the same day): ALL backend and desktop work in part 4 (R1–R6, D1–D3) is now DONE and tested.
Only the Android app itself is left.** Items that are finished are marked ✅ below.

**Update 2026-12-07: the Android app is DONE** (all slices, Java, Lithuanian UI, emulator). 34 unit tests and 70 Espresso tests pass
on a clean test database. How to build, run and test it: `docs/ANDROID_README.md`. Contract finding: the server allows ONE
review per author per reservation (not one per target).

Before you do anything:

1. Read `CLAUDE.md` in the repo root. **It still applies.** The user is a student who wants to learn: small steps,
   simple English, explain every new term (Activity, Fragment, Intent, ViewModel, Retrofit, ...) in one sentence with a
   C++/Go/Python/TypeScript comparison, show a way to check each step, and write complete code only when the user says
   "write it" (then explain the important lines). Android and Kotlin/Java-on-Android are **new** to the user.
2. Read `docs/README.md` (the endpoint table and the role table) and `docs/REST_STUDY_GUIDE.md` part 11 (login).
3. Do **not** build everything at once. Work in vertical slices (part 6), one screen after another.

---

## 1. The assignment (short)

A system where pet owners register pets, search and book pet-care services, chat with providers and leave reviews;
providers manage services, working time and reservations; administrators supervise everything.

Three programs and one database:

| Part | For whom | State |
| --- | --- | --- |
| Desktop app (JavaFX) | administrators, company managers | ✅ built (LAB1, LAB2) + Hibernate, login, calendar, chat, report, comment moderation |
| Web backend (Spring Boot REST) in `pet-registry-api/` | the Android app | ✅ built, **all requirements covered** (part 3, part 4) |
| **Android app** | **pet owners and caretakers** | **not started — this guide** |
| Shared MySQL (XAMPP), schema in `docs/schema.sql` | all | ✅ built, new tables added. **Re-import `docs/schema.sql` into an old `pet_registry` database** |

The lecturer's points (in brackets) tell you what is worth the most work. See part 2.

---

## 2. Requirements and where we are

Legend (updated: every REST and Desktop cell is now ✅, only the Android column is open): ✅ done · 🟡 partly · ❌ not done. "Android" = what the Android app must show for it.

| # | Requirement (points) | REST | Desktop | Android | What is missing |
| --- | --- | --- | --- | --- | --- |
| 1 | Parts of the system (0.5) | ✅ Hibernate/JPA | ✅ Hibernate/JPA (D1 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 2 | Login with username + password, BCrypt hash (0.25) | ✅ | ✅ login window (D2 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 3 | Everybody sees only what their role needs (0.25) | ✅ contact data hidden (R1 done) | ✅ manager sees only own company (D2 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 4 | Four user types (0.5) | ✅ | ✅ | owner + caretaker only | Android shows only PET_OWNER and CARETAKER |
| 5 | Admin sees and manages everything, full CRUD (0.5) | ✅ | ✅ (new tables: admin reads/deletes messages, moderates comments) | — | — |
| 6 | Service search and filters + sorting (1) | ✅ (R2 done) | n/a | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 7 | Manager: create/edit service, price, animals, caretakers, **working time**, pause, **history** (1) | ✅ | ✅ (Kalendorius tab) | n/a | — |
| 8 | **Calendar** with free times, work days/hours, breaks, vacations, capacity (1) | ✅ (R3 done) | ✅ editor (D3 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 9 | Reservation statuses and changes (0.25) | ✅ | ✅ | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 10 | **Messages** on a reservation, unread highlighted (1) | ✅ (R4 done) | ✅ manager chat (D3 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 11 | **Doing the service**: start/end, actions, photos, distance, fed, incident (0.5) | ✅ (R5 done, incl. photo upload) | ✅ read-only report view (D3 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 12 | Reviews after a completed reservation, 1–5, one per person, averages (0.5) | ✅ | ✅ | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |
| 13 | **Public comments** on a provider profile, replies without depth limit (1) | ✅ (R6 done) | ✅ admin moderation tab (D3 done) | ✅ (tested on emulator)| done: see docs/ANDROID_README.md |

**Order of value for the Android app** (points × how much it needs new backend): search (1), booking and statuses
(core), reviews (0.5, backend ready), then messages (1), calendar (1), comments (1), service execution (0.5).

---

## 3. Facts about the current REST API (do not rediscover them)

- Folder `pet-registry-api/`, Spring Boot 4, Java 21, package `com.example.petregistryapi`, port **8080**.
- **Login is custom, not Spring Security** (a Spring Security version was removed from `main` on purpose).
  `POST /api/auth/login` → `{id, role, fullName, companyId, token, expiresInHours}`. Every other `/api` call sends
  `Authorization: Bearer <token>`. Tokens last 12 h and are re-checked against the database on every request
  (a blocked user is refused at once). Public: `GET /`, `/view/services`, `/api/health`, `POST /api/auth/login`,
  `POST /api/auth/register` (creates a PET_OWNER).
- **A manager or admin can log in through the API too.** The Android app must refuse them with a message like
  "use the desktop program" (the API does not refuse them).
- Roles: `ADMIN`, `COMPANY_MANAGER`, `CARETAKER`, `PET_OWNER`. The full table of who may do what is in
  `docs/README.md`. Roles limit what you **see** too: `GET /api/reservations` gives an owner only their own, a caretaker
  only the assigned ones.
- **Errors** are JSON (`ProblemDetail`): `{"status":400,"title":"Bad Request","detail":"Neteisingi duomenys",
  "fields":{"petId":"Šis gyvūnas nepriklauso šeimininkui"}}`. 400 = wrong data (`fields` names the inputs),
  401 = no/bad token or wrong password, 403 = role may not do it (or blocked), 404 = not found or not yours,
  409 = a business rule refuses. The Android app should show `fields` next to the right input, and `detail` otherwise.
- **Dates:** `LocalDateTime` without time zone as text: `"2027-03-15T10:00:00"`. Dates in the URL: `2027-03-15`.
  Money: `BigDecimal` → JSON number. Enums are text (`PENDING`, `DOG`, ...).
- Test accounts (after importing `docs/schema.sql`): `admin` / `admin123`; the others use `Slaptazodis1`:
  `anna`, `jonas`, `greta` (owners 7, 8, 9), `tomas` (caretaker 4, company 1), `egle` (caretaker 5, company 2),
  `lukas` (independent caretaker 6), `rasa`, `mantas` (managers).
- Try every request in `pet-registry-api/api-demo.http` (IntelliJ HTTP client). It shows the exact JSON.
- A script that calls every endpoint as every role (350 checks) was written in a temporary folder and may be gone.
  When you add endpoints, write tests for them **in the repo** (for example `pet-registry-api/api-tests/`) so they stay.
- Known limits (still true): `pets.photo_path` exists but no endpoint sets it (the pet picture is not required);
  no logout (token lives until it expires). The caretaker contact-data leak (R1) is **fixed**: only the admin, the
  caretaker himself and the manager of his company get username, e-mail and phone.

### What the Android app can already use (no backend change needed)

| Android feature | Endpoints |
| --- | --- |
| Register, login, profile | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `PUT /api/owners/{id}`, `PUT /api/caretakers/{id}` |
| My pets (owner) | `GET /api/pets`, `POST /api/pets`, `GET/PUT/DELETE /api/pets/{id}` |
| Search services | `GET /api/services` with `type, minPrice, maxPrice, city, species, size, minDuration, maxDuration, location, title`; `GET /api/services/{id}`; `GET /api/services/{id}/caretakers` |
| Book | `POST /api/reservations` `{petId, serviceId, caretakerId?, start}` |
| My reservations | `GET /api/reservations?status=&from=&to=`, `GET /api/reservations/{id}`, `PUT /api/reservations/{id}` (while PENDING) |
| Owner: cancel | `PATCH /api/reservations/{id}/status?to=CANCELLED` |
| Caretaker: work | `PATCH /api/reservations/{id}/status?to=CONFIRMED / REJECTED / IN_PROGRESS / COMPLETED` |
| Reviews | `GET /api/reservations/{id}/review-targets`, `POST /api/reservations/{id}/reviews`, `GET /api/reviews?targetUserId=`, `PUT/DELETE /api/reviews/{id}` |
| Ratings | `averageRating` is inside caretaker, owner and company answers |
| Companies, caretakers | `GET /api/companies`, `GET /api/caretakers` |

---

## 4. Work OUTSIDE the Android app — ✅ ALL DONE (2026-12-06)

> **Status: R1 ✅ R2 ✅ R3 ✅ R4 ✅ R5 ✅ R6 ✅ — D1 ✅ D2 ✅ D3 ✅.** The text below is kept as the description of what was
> built. The real endpoints are in the table that follows, and in `docs/README.md` and `pet-registry-api/api-demo.http`.
> Decisions that were made without asking (change them only if the user wants): capacity = per **caretaker**
> (`users.max_concurrent_animals`, empty = 1); distance = real, with `companies.latitude/longitude` and haversine
> (`lat`, `lng`, `maxDistanceKm`); comments = **tree** by default, `?flat=true` gives a flat list; an admin "removes"
> a comment = hides the text and keeps the replies, `?hard=true` deletes the whole branch; an admin reads and deletes
> messages but does not write them; photos are stored in `pet-registry-api/uploads/` (outside Git), max 5 MB, JPEG/PNG.

### New endpoints (all need a token) — what Android calls

| Feature | Endpoints |
| --- | --- |
| R2 search | `GET /api/services?minRating&date&time&lat&lng&maxDistanceKm&sort=title|price|distance|rating|popularity&dir`; the answer has `companyRating`, `popularity`, `distanceKm` |
| R3 calendar | `GET /api/services/{id}/availability?date&caretakerId` (free start times); `GET /api/caretakers/{id}/calendar`, `GET .../calendar/day?date`; `PUT .../work-hours` and `.../breaks` (body `{items:[...]}`); `PATCH .../capacity?value`; `POST .../time-off`; `GET, POST /api/companies/{id}/time-off`; `PUT, DELETE /api/time-off/{id}`. Booking, editing and assigning a caretaker now check the calendar (409 if the time is not free) |
| R4 messages | `GET, POST /api/reservations/{id}/messages`; `GET /api/reservations/{id}/participants`; `PATCH /api/reservations/{id}/messages/read`; `GET /api/messages/unread` (counts for the red dots); `PUT, DELETE /api/messages/{id}` |
| R5 execution | `GET, PUT /api/reservations/{id}/report`; `GET, POST /api/reservations/{id}/photos` (multipart field `file`); `GET, DELETE /api/photos/{id}`; `GET, POST /api/reservations/{id}/incidents`; `DELETE /api/incidents/{id}`. Status changes set the real start (IN_PROGRESS) and end (COMPLETED) |
| R6 comments | `GET, POST /api/caretakers/{id}/comments` and `/api/companies/{id}/comments` (`?flat=true`); `PUT /api/comments/{id}`; `DELETE /api/comments/{id}?hard=true` (admin) |

The REST tests (about 630 checks) are in the repo, see `pet-registry-api/api-tests/README.md`.

### (original plan, for reference)

The user asked to be told when something must be done on the REST or GUI level. These are the items. Suggest to the
user to do each one in its **own conversation or step**, with the database change first (`docs/schema.sql` is shared by
the desktop app and the REST API, so a new table must not break the desktop app).

### Database (docs/schema.sql) — new tables, additive only

Add them to `schema.sql` (with demo data), keep column names in snake_case. Proposals:

| For | Table / columns |
| --- | --- |
| R3 calendar | `work_hours(id, caretaker_id, day_of_week, start_time, end_time, break_start, break_end)`; `time_off(id, caretaker_id NULL, company_id NULL, from_at, to_at, kind ENUM('VACATION','UNAVAILABLE'), note)`; `max_concurrent_animals INT` on `users` (caretaker) or on `services` — ask the user which |
| R4 messages | `messages(id, reservation_id, sender_id, recipient_id NULL, body, sent_at, read_at NULL, edited_at NULL)` |
| R5 execution | on `reservations`: `actual_start`, `actual_end`, `actions_description`, `fed BOOLEAN NULL`, `walk_distance_km DECIMAL NULL`; `reservation_photos(id, reservation_id, file_path, uploaded_at)`; `incidents(id, reservation_id, reported_by, description, created_at)` |
| R6 comments | `provider_comments(id, caretaker_id NULL, company_id NULL, author_id, parent_id NULL → provider_comments.id, body, created_at, edited_at NULL, removed BOOLEAN)` (exactly one of `caretaker_id` / `company_id`; replies copy the profile of their parent) |
| R2 search | `companies.latitude`, `companies.longitude` (only if distance is wanted) |

### REST work (pet-registry-api)

- **R1 ✅ — privacy fix (requirement 3).** `CaretakerResponse` and `GET /api/services/{id}/caretakers` show username,
  e-mail and phone to every logged-in user. Give owners and caretakers a smaller answer (name, bio, experience,
  company, rating). Keep the full one for admins and the person themselves. Small change; do it before Android.
- **R2 ✅ — search (requirement 6).** In `GET /api/services` add: `minRating` (average rating of the company), `sort`
  (`price`, `rating`, `popularity`, `distance`) with `dir`, `availableFrom` + `availableTo` or `date` (needs R3),
  and make `ServiceResponse` return `companyRating` and `popularity` (number of reservations) so the app can show them.
  Distance: either `lat` + `lng` parameters with company coordinates (haversine), or skip distance and keep "city" —
  the requirement says "city **or** distance", so city alone is enough; ask the user. Also add `serviceId` to
  `GET /api/reservations` (the manager's "reservation history of a service", requirement 7).
- **R3 ✅ — calendar (requirement 8 and 7).** CRUD for work hours, breaks, time off, capacity (caretaker for self, manager
  for the caretakers of their company, admin for all). The key endpoint:
  `GET /api/services/{id}/availability?date=2027-03-15[&caretakerId=]` → free start times. A time is free when: it is
  inside working hours and not in a break or time off, the service fits before the end of work, and the number of
  animals at that time is below the maximum. **`POST /api/reservations` must also check this**, otherwise the
  calendar means nothing. (Currently nothing stops two bookings at the same time.)
- **R4 ✅ — messages (requirement 10).** `GET /api/reservations/{id}/messages`, `POST` the same URL,
  `PUT /api/messages/{id}` (only the sender; sets `edited_at`), `PATCH /api/reservations/{id}/messages/read` (marks the
  caller's unread as read, sets `read_at`), and `GET /api/messages/unread` (counts per reservation, for the red dots).
  Who: the owner, the assigned caretaker and the manager of the service's company (and admin). No polling push: the
  app polls every few seconds while the chat is open.
- **R5 ✅ — doing the service (requirement 11).** Caretaker-only: start (`actual_start`, status IN_PROGRESS), finish
  (`actual_end`, COMPLETED), `PUT` the report (actions text, fed, distance — distance only for walking services),
  photos as `multipart/form-data` saved in a folder on the server (for example `uploads/`, outside Git; add it to
  `.gitignore`) and served back by a `GET` that checks the role; incidents `POST/GET`. Check size and file type of
  uploads. Pet photo (`pets.photo_path`) can use the same upload code.
- **R6 ✅ — comments (requirement 13).** `GET /api/caretakers/{id}/comments` and `/api/companies/{id}/comments` return a
  **tree** (a recursive DTO with `replies`) or a flat list with `parentId` — ask the user which they prefer; a flat list
  is simpler for Android to page. `POST` (new top comment or reply with `parentId`), `PUT /api/comments/{id}` (author
  only, sets `edited_at`), `DELETE /api/comments/{id}` (admin; decide: mark `removed` and keep the replies — recommended —
  or remove the whole branch).
- Every new endpoint: role checks in the service (like the others), validation messages in Lithuanian, a test, and a
  request in `api-demo.http`, and a row in the README endpoint table.

### Desktop (GUI) work — the user must be told

- **D1 ✅ — Hibernate/JPA (requirement 1).** *Done: `repo/jpa` + `db/JpaManager`; `module-info.java` was removed, start the app with `Launcher` or `mvnw javafx:run`.* The assignment says the desktop app and the web backend connect to the DB
  with **Hibernate/JPA**. The desktop app uses JDBC (`repo/jdbc`, `DatabaseManager`). This is a data-layer change
  (new `repo/jpa` implementations behind the same `Repository` interfaces; the architecture was built for this swap).
  It is independent of Android, but it is part of the grade. Ask the user to confirm with the lecturer whether the
  LAB2 JDBC version is accepted for this requirement; if not, plan it.
- **D2 ✅ — login and roles (requirements 2, 3).** *Done: login window, memory admin `admin`/`admin123`.* The desktop program has no login: everybody is an administrator.
  It needs a login window (BCrypt check against `users`), blocked users refused, and then: **ADMIN** sees all
  tabs; **COMPANY_MANAGER** sees only their company's services, caretakers and reservations, cannot open the Users and
  Companies tabs. The Android users (owner, caretaker) must not be able to log into the desktop program.
- **D3 ✅ — screens for the new features.** *Done: tabs Kalendorius and Komentarai, buttons Žinutės and Ataskaita on Rezervacijos.* Calendar editor (work hours, breaks, time off, capacity) for managers
  (R3); chat panel on the reservation for managers (R4); read-only view of the execution report, photos and incidents
  (R5); moderation tab for comments, where the admin removes bad ones (R6); admin CRUD for messages/comments if the
  lecturer wants "all CRUD" literally (requirement 5). Also the service search of the desktop (not required to change).
- Each desktop change must keep the existing behavior (the app also runs on in-memory data for LAB1).

---

## 5. The Android app — design

### Who uses it

Only **PET_OWNER** and **CARETAKER** (requirement 4). After login, send the user to the owner area or the caretaker
area by `role`. For ADMIN and COMPANY_MANAGER show "Use the desktop program" and clear the token.

### Technology (propose, then ask the user)

- **Language:** Java or Kotlin? The user knows Java terms better than Kotlin but is also new to Java. Recommend
  **Java** to match the rest of the project, unless the course teaches Kotlin — **ask**.
- Android Studio, Gradle, `minSdk 26`, a recent `compileSdk`. Material Components, RecyclerView, ViewBinding,
  Navigation component (one `MainActivity` with fragments) — keep the number of concepts small.
- **Networking: Retrofit 2 + OkHttp + Gson.** One `ApiService` interface (like the desktop `Repository` interfaces),
  one OkHttp interceptor that adds `Authorization: Bearer`, and one place that turns an error answer into a message.
  A 401 anywhere → clear the token → back to the login screen.
- **Layers (mirrors the desktop):** `ui` (fragments) → `ViewModel` (+`LiveData`) → `repository` → `ApiService`.
  UI code never builds URLs; repositories never touch views.
- **Token storage:** `SharedPreferences` (EncryptedSharedPreferences is better; explain the difference).
- **Images:** Glide for showing, the system photo picker/camera for choosing (R5).
- **Language of the UI:** Lithuanian, in `strings.xml` (not hard-coded in layouts). The API messages are Lithuanian too.
- **Time:** the API uses local date-times without zones; use `java.time` (`LocalDateTime`) with a Gson adapter, and
  enable core library desugaring if `minSdk` < 26.

### Running it against the API

- Emulator reaches the PC at **`http://10.0.2.2:8080/`** (not `localhost`). A real phone needs the PC's LAN IP, the
  same Wi-Fi, and Windows Firewall open for port 8080.
- Plain `http` is blocked by default on Android 9+. For development only, allow it with a `network_security_config`
  for `10.0.2.2` (do not use `usesCleartextTraffic="true"` for everything). Explain why.
- Start order: XAMPP MySQL → `PetRegistryApiApplication` → emulator.
- **Never** point tests at the user's real `pet_registry` data without saying so. Use the XAMPP MySQL only (the user
  said: never download another database server).

### Screens

**Common:** Login · Register (owner) · Profile (edit own data, see own average rating) · Logout.

**Owner (PET_OWNER):**
1. *My pets* — list, add, edit, delete (refused with a message if it has reservations).
2. *Search services* — filters (part 3 table; more after R2), sort, result cards (title, company, city, price,
   duration, rating); detail screen; choose a caretaker of the company.
3. *Book* — choose pet, date/time (free times after R3), optional caretaker → `POST /api/reservations`.
4. *My reservations* — list with status chips, filter by status; detail; edit while PENDING; cancel.
5. *Reservation detail* — status, the caretaker, reviews, **chat** (R4), service report and photos (R5).
6. *Review* — after COMPLETED: stars 1–5, comment; targets from `review-targets`.
7. *Provider profile* — rating, reviews, **public comments with replies** (R6).

**Caretaker (CARETAKER):**
1. *My reservations / today* — assigned reservations, filter by status and date.
2. *Reservation detail* — confirm / reject; start; **service form** (R5: actions, fed, distance, photos, incident);
   finish; **chat** (R4); review the owner and rate the pet's behavior (needs `petBehaviorRating`).
3. *My calendar* — work days, hours, breaks, time off, capacity (R3).
4. *My profile* — bio, experience, rating, public comments (R6).

**Unread messages** (requirement 10) must be visually different: bold title, a dot or a badge with a count, in the
reservation list and on the chat tab.

---

## 6. Build order (vertical slices)

One slice = one working screen, tested by the user on the emulator. Do not start a slice before the previous one
runs. After each: say what to run and what the user should see, and ask one short question about the code.

**Phase A — works with the REST API as it is (no backend change)**

| Slice | Goal | Check |
| --- | --- | --- |
| A0 | Install and check: Android Studio, SDK, emulator. Create the project (package `com.example.petregistry.android` or similar), run "Hello". | Emulator shows the app |
| A1 | Network base: Retrofit, `ApiService`, interceptor, error parser. Call `GET /api/health` (public). | Log shows `status: UP` |
| A2 | Login + token storage + role routing + logout; register an owner. | `anna` lands in the owner area; `rasa` is refused |
| A3 | Owner: my pets (list, add, edit, delete). | New pet also appears in the desktop app (same DB) |
| A4 | Owner: search services (current filters) + detail. | Filter by type and city gives the same as the `.http` file |
| A5 | Owner: book a service; my reservations list + detail + cancel. | A new PENDING reservation shows in the desktop Reservations tab |
| A6 | Caretaker: my reservations and status buttons (confirm, reject, start, complete). | Owner sees the new status |
| A7 | Reviews: write after COMPLETED; show ratings; profile screen. | Average changes in the caretaker's answer |

**Phase B — the database, REST and desktop parts are ✅ DONE; only the Android screen of each slice is left.**

| Slice | Backend first | Then Android |
| --- | --- | --- |
| B1 ✅ backend | R1 privacy fix | Caretaker list without contact data |
| B2 ✅ backend | R2 search | Rating filter, sorting, nicer result cards |
| B3 ✅ backend | R3 calendar (+ D3 editor for managers) | Caretaker calendar; free times in the booking screen |
| B4 ✅ backend | R4 messages (+ D3 chat for managers) | Chat with unread highlighting |
| B5 ✅ backend | R5 execution (+ photo upload) | Service form with photos for the caretaker |
| B6 ✅ backend | R6 comments (+ D3 moderation) | Comment tree on provider profiles |

**Phase C — polish:** loading and empty states, pull-to-refresh, error messages from `fields`, rotation, a short
`docs/ANDROID_README.md` (how to build and run), the final check against the requirement table in part 2.

---

## 7. Rules for the next conversation

- Start by asking the user the open questions below. Do not guess.
- One slice at a time. Before changing files, say what you will change and why (as `CLAUDE.md` asks).
- Backend or desktop change needed? **Stop and tell the user** which item (R-/D-number), what it is for, and let them
  choose whether to do it now. Do not silently change REST or desktop code while "building Android".
- Keep REST and desktop rules the same (delete rules, status steps, validation). The API is the only door for Android;
  Android never talks to MySQL.
- Commit and push only when the user asks. Remember: `main` on GitHub was force-pushed on 2026-12-06 to replace an older
  Spring Security version; a local branch `backup-old-origin-main` holds the old remote state.
- Explain in depth how the program runs (the user prefers walk-throughs of real requests over trivia questions): for
  each slice, follow one real request from the tap on the screen to the SQL and back.

## 8. Open questions to ask the user at the start

1. Java or Kotlin for Android? Is there an Android course template or version requirement (min SDK, libraries)?
2. Is Android Studio installed, with an emulator? Is a real phone available?
3. ~~Distance~~ — answered by the implementation (real distance + city). Does the Android app need the phone's GPS for `lat`/`lng`?
4. ~~Capacity~~ — implemented per **caretaker**. Tell the user if they want it per service instead.
5. ~~Comments~~ — implemented: nested tree (or `?flat=true`); admin hides one comment (replies stay) or `?hard=true` deletes the branch.
6. ~~Desktop D1~~ — done: the desktop now uses Hibernate/JPA, so this question is closed.
7. ~~Which backend items first~~ — all of R1–R6 are done, so Android can use every endpoint from the start.
8. The title of the Android screens and the app name — Lithuanian only?
