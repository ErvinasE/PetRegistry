# Pet Registry

A desktop app for a pet-care service registry: users (4 roles), companies, services, pets, reservations and reviews.
Course project for *Programavimo technologijos* (VILNIUS TECH).

- **Java 21**, **JavaFX 21** (FXML, made with Scene Builder), **Maven** (wrapper included)
- **LAB1:** class diagram + JavaFX GUI with CRUD for every class
- **LAB2:** the same GUI on a **MySQL / MariaDB** database (XAMPP). The desktop app and the REST API both use **Hibernate / JPA**

## Run it

Requirements: **JDK 21 or newer**. Maven does not need to be installed; the project has its own wrapper (`mvnw`).

```
mvnw javafx:run            (Windows: mvnw.cmd javafx:run)
```

Or in IntelliJ IDEA: open the folder as a Maven project and run `com.example.petregistry.Launcher`.
There is no `module-info.java` any more (Hibernate runs on the classpath), so always start with `Launcher` or `mvnw javafx:run`.

**Login:** the program asks for a login first. Only an **administrator** and a **company manager** may use the desktop app.
Logins: `admin` / `admin123`, or `rasa` / `Slaptazodis1` (manager of Letenėlė); all accounts are in `demo-accounts.txt`. A manager sees only the services,
caretakers and reservations of his own company, and has no Vartotojai or Gyvūnai tabs. On Komentarai he sees the comments
about his company and its caretakers and answers them.
The menu **Duomenų bazė → Pakeisti duomenų bazę…** connects to another database and asks for the login again.

**New tabs and buttons:** **Kalendorius** (work hours, breaks, vacations,
how many animals at once, company days off), **Komentarai** (answer comments, edit your own; admin also hides or deletes), and on Rezervacijos the
buttons **Žinutės** (chat; the column „Naujos žinutės“ and bold rows show unread messages) and **Ataskaita** (what the caretaker
wrote; the admin can correct it and delete an incident). On Paslaugos: **Rezervacijų istorija** (every reservation of a
service) and, in the service form, the caretakers who may do the service (none ticked = every caretaker of the company).
A reservation is checked against the caretaker's calendar when it is saved. Only the admin deletes reservations and
edits, switches off or deletes reviews (in the reservation form).

**There is no memory mode any more.** All data lives in MySQL. The first window asks for the database address
(defaults for XAMPP: `jdbc:mysql://localhost:3306/pet_registry`, user `root`, empty password). The program does not start without a connection.

## Prepare the database (before the first start)

1. Start **XAMPP** → MySQL **Start**.
2. Import [`schema.sql`](schema.sql): phpMyAdmin (`http://localhost/phpmyadmin`) → **Import** → choose the file → **Go**.
   Or from the command line: `C:\xampp\mysql\bin\mysql.exe -u root < docs\schema.sql`.
   It creates the database `pet_registry` with all tables **and the demo data** (users, companies, services, pets, reservations, reviews).
   (Careful: it deletes an existing `pet_registry` database first.)
**An old `pet_registry` database must be imported again**: the schema has new tables and columns (calendar, messages, report, comments).
If you only need the newest table (`service_caretakers`, the caretakers assigned to a service), run the migration instead:
`C:\xampp\mysql\bin\mysql.exe -u root pet_registry < docs\migrations\001_service_caretakers.sql` (it keeps your data).
3. Start the app and press **Prisijungti** in the first window (the defaults fit XAMPP). The status bar shows "Prisijungta prie DB".

Everything you change while connected is saved in MySQL and is still there after restarting the app.

**Demo logins:** `admin` / `admin123`; all other demo users (`rasa`, `tomas`, `anna`, …) / `Slaptazodis1`.

## Web service (LAB3)

A separate Spring Boot program in [`../pet-registry-api`](../pet-registry-api). It uses **the same database** as the
desktop app, so a change made in one program is visible in the other.

### Start it

1. Start **XAMPP** → MySQL **Start**.
2. Create the database from [`schema.sql`](schema.sql) (see "Connect to the database" above).
3. In the folder `pet-registry-api`:

```
mvnw.cmd spring-boot:run
```

Or in IntelliJ IDEA: run `PetRegistryApiApplication`. It is ready when the log says `Tomcat started on port 8080`.
Open `http://localhost:8080`.

**Demo requests:** open [`api-demo.http`](../pet-registry-api/api-demo.http) in IntelliJ IDEA and run the requests
from top to bottom (later requests use ids and tokens saved by earlier ones). The booking requests use dates in March
2027; `start` must be in the future.

### Login and roles

The web service does everything the desktop app does, but **every user logs in** and gets the rights of their role.

1. `POST /api/auth/login` with `{"username": "...", "password": "..."}` → the answer has a `token`.
2. Every other `/api/...` request sends the header `Authorization: Bearer <token>`.
3. Without a good token the answer is **401**. If the role may not do the action, it is **403**.

The token is signed with a secret that only the server knows (HMAC-SHA256) and expires after 12 hours
(`app.security.token-hours`). The role is **not** in the token: the server reads the user from the database on every
request, so a blocked user is refused at once. Set `app.security.token-secret` in `application.properties` to keep
tokens valid after a restart; if it is empty, a random secret is made at every start.

Public (no token): `GET /`, `GET /view/services`, `GET /api/health`, `POST /api/auth/login`, `POST /api/auth/register`.

| Role | Can do |
| --- | --- |
| **ADMIN** (administratorius) | Everything: all users (all four roles, block), companies, services, pets, reservations, reviews |
| **COMPANY_MANAGER** (įmonės vadovas) | Change **their** company, hire and release its caretakers; create, change, pause and delete **its** services; see the reservations of its services, confirm / reject / start / complete them and choose the caretaker |
| **CARETAKER** (prižiūrėtojas) | Change their own profile; see the reservations assigned to them and the pets in them; confirm / reject / start / complete them; write reviews |
| **PET_OWNER** (augintinio šeimininkas) | Change their own profile; add, change and delete their own pets; book, change and cancel their own reservations; write reviews. Everybody who is logged in can read services, companies and caretakers |

### Endpoints

`id`s in `{...}`. `?` lists the optional filters. "any" = every logged-in user.

| Method and path | Who | What it does |
| --- | --- | --- |
| `GET /` · `GET /view/services` · `GET /api/health` | public | HTML start page · services table · status |
| `POST /api/auth/login` | public | Login, answer has the `token` |
| `POST /api/auth/register` | public | Create a PET_OWNER account |
| `GET /api/auth/me` | any | The profile of the token's owner |
| `GET /api/users` `?search&role&blocked` | admin | Users of all four roles (the desktop Users tab) |
| `POST /api/users` · `PUT, DELETE /api/users/{id}` | admin | Create (role in the body) · change · delete (same delete rules as the desktop app) |
| `GET /api/users/{id}` | admin, or that user | One user |
| `PATCH /api/users/{id}/blocked?value=true` | admin | Block / unblock (a blocked user is locked out at once) |
| `GET /api/owners` `?search&blocked` · `POST /api/owners` | admin | List / create owners |
| `GET, PUT /api/owners/{id}` | admin, or that owner | One owner |
| `DELETE /api/owners/{id}` | admin | Delete an owner |
| `GET /api/caretakers` `?search&companyId` · `GET /api/caretakers/{id}` | any | Caretakers (with `averageRating`). Username, e-mail and phone only for admin, the caretaker, and the manager of his company |
| `POST /api/caretakers` · `DELETE /api/caretakers/{id}` | admin | Create / delete |
| `PUT /api/caretakers/{id}` | admin, or that caretaker | Change (only an admin changes the company) |
| `GET /api/companies` `?search&city&active` · `GET /api/companies/{id}` | any | Companies (with service / caretaker counts, `averageRating` = its own reviews, `providerRating` = with its caretakers' reviews, the same number as `companyRating` in the search) |
| `POST /api/companies` · `DELETE /api/companies/{id}` | admin | Create / delete |
| `PUT /api/companies/{id}` | admin, or the manager of it | Change |
| `PUT, DELETE /api/companies/{id}/caretakers/{caretakerId}` | admin, or the manager of it | Hire (an independent caretaker) / release |
| `GET /api/services` `?type&companyId&minPrice&maxPrice&title&minDuration&maxDuration&location&status&species&size&city` | any | Services. Owners and caretakers get only bookable ones |
| `GET /api/services/{id}` · `GET /api/services/{id}/caretakers` | any | One service · who can do it |
| `GET /api/services/{id}/reservations` | admin, or the manager of its company | Reservation history of the service, newest first |
| `POST /api/services` · `PUT, DELETE /api/services/{id}` | admin, or the manager of its company | Create / change / delete (with reservations: only deactivated → 200). `caretakerIds` = the caretakers assigned to it (only of its company; empty = everybody; left out = keep) |
| `PATCH /api/services/{id}/availability?temporarilyUnavailable=true` | admin, or the manager of its company | "Temporarily not provided" on / off |
| `GET /api/pets` `?name&species&ownerId&size&bornFrom&bornTo&minWeight&maxWeight` | any, own part | Admin: all. Owner: own. Caretaker / manager: pets of their reservations |
| `GET /api/pets/{id}` | admin, owner, or a caretaker / manager of a reservation of it | One pet |
| `POST /api/pets` · `PUT, DELETE /api/pets/{id}` | admin, or the owner | Add (admin gives `ownerId`) / change / delete |
| `GET, POST /api/owners/{ownerId}/pets` | admin, or that owner | The first URLs of the app |
| `GET /api/reservations` `?status&ownerId&from&to&search&minPrice&maxPrice` | any, own part | Admin: all. Manager: their company's. Caretaker: assigned. Owner: own |
| `GET /api/reservations/{id}` | admin, or a person of it | One reservation |
| `POST /api/reservations` | owner, admin | Book (admin gives `ownerId`). Not for a blocked owner (400) |
| `PUT /api/reservations/{id}` | admin, owner (while PENDING) | Change pet, caretaker, start |
| `DELETE /api/reservations/{id}` | admin | Delete (its reviews go with it) |
| `PATCH /api/reservations/{id}/status?to=` | person of it | Owner: CANCELLED. Caretaker / manager: all except CANCELLED. Admin: any allowed step |
| `PATCH /api/reservations/{id}/caretaker?caretakerId=` | admin, manager of its company | Choose / clear the caretaker |
| `GET, POST /api/owners/{ownerId}/reservations` · `PATCH .../{id}/cancel` | that owner, admin | The first URLs of the app |
| `GET /api/caretakers/{caretakerId}/reservations` · `PATCH .../{id}/status?to=` | that caretaker, admin | The first URLs of the app |
| `GET /api/reservations/{id}/reviews` · `GET .../review-targets` | person of it | Its reviews · who the author may review |
| `POST /api/reservations/{id}/reviews` | owner or caretaker of it (admin: `authorId`) | Write a review (only COMPLETED) |
| `GET /api/services` also takes `minRating&date&time&lat&lng&maxDistanceKm&sort=title|price|distance|rating|popularity&dir` | any | Rating filter, free time on a date, distance, sorting. The answer has `companyRating`, `popularity`, `distanceKm` |
| `GET /api/services/{id}/availability?date&caretakerId` | any | Free start times of a day |
| `GET /api/caretakers/{id}/calendar` · `.../calendar/day?date` | admin, the caretaker, manager of his company | Hours, breaks, time off, bookings |
| `PUT /api/caretakers/{id}/work-hours` · `.../breaks` · `PATCH .../capacity?value` | same | Replace hours / breaks · animals at the same time |
| `POST /api/caretakers/{id}/time-off` · `GET, POST /api/companies/{id}/time-off` · `PUT, DELETE /api/time-off/{id}` | same (company: admin, its manager) | Vacations and "not provided" periods |
| `GET, POST /api/reservations/{id}/messages` · `GET .../participants` · `PATCH .../messages/read` | people of the reservation (admin only reads) | Chat |
| `GET /api/messages/unread` · `PUT, DELETE /api/messages/{id}` | caller · the sender (admin may delete) | Unread counts per reservation · edit / delete |
| `GET, PUT /api/reservations/{id}/report` | read: people of it. Write: the assigned caretaker (admin), while IN_PROGRESS / COMPLETED | Actions, fed, walk distance, real start and end |
| `GET, POST /api/reservations/{id}/photos` · `GET, DELETE /api/photos/{id}` | same | Photos (multipart `file`, JPEG / PNG, max 5 MB) |
| `GET, POST /api/reservations/{id}/incidents` · `DELETE /api/incidents/{id}` | same | Problems during the visit |
| `GET, POST /api/caretakers/{id}/comments` · `/api/companies/{id}/comments` (`?flat=true`) · `PUT /api/comments/{id}` | any · author | Public comment tree, replies of any depth |
| `DELETE /api/comments/{id}` (`?hard=true`) | admin | Hide (replies stay) or delete the whole branch |
| `GET /api/reviews` `?reservationId&targetUserId&targetCompanyId` · `GET /api/reviews/{id}` | any | Active reviews (admin sees inactive too) |
| `PUT, DELETE /api/reviews/{id}` | its author, admin | Change / delete |
| `PATCH /api/reviews/{id}/deactivate` | admin | Hide a review (not counted in the average) |

Errors come back as JSON (`ProblemDetail`): **400** wrong data (with a `fields` map), **401** no or bad token or wrong
password, **403** your role may not do this (or the user is blocked), **404** not found (also somebody else's
reservation or pet), **409** a business rule refuses the action.

The business rules are the same as in the desktop app (delete rules, status steps, review rules, validation).

## Project structure

```
controller (JavaFX)  →  service (rules, validation)  →  repo interface  ←  repo.jpa  →  db.JpaManager (Hibernate)
```

| Package | What is in it |
| --- | --- |
| `model` | The classes from the diagram (`lab1-classes.puml`) |
| `repo`, `repo.jpa` | Storage interfaces and their Hibernate implementations.  |
| `service` | All rules: validation (all errors at once), delete rules, status transitions, transactions |
| `controller` + `resources/.../view/*.fxml` | Tabs, forms and dialogs |
| `db` | `JpaManager` (the Hibernate SessionFactory, sessions and transactions) and readable database errors |

Controllers never contain SQL, and the repository code never imports JavaFX.

## Documents

| File | Contents |
| --- | --- |
| [`lab1-classes.puml`](lab1-classes.puml) / `.png` | Class diagram |
| [`schema.sql`](schema.sql) | Database schema + demo data |

## Checks (`../temp_tests`)

Small programs that drive the real app or services from code and print `PASS` / `FAIL`
(e.g. `M9Check` for reservations, `M12Check` for the JDBC repositories, `M13Check` for the GUI on the database).
The database checks use a **separate** database `pet_registry_test`, created from `schema.sql` without the demo block:

```
sed -e '/DEMO DATA START/,/DEMO DATA END/d' -e 's/pet_registry/pet_registry_test/g' docs/schema.sql | C:/xampp/mysql/bin/mysql.exe -u root
```

(Git Bash.) Your `pet_registry` database is never touched by the checks.
