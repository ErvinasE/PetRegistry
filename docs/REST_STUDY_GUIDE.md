# REST API study guide

This file explains what was built in `pet-registry-api/`, how it works, and how to learn it well enough to defend it.
The plan is in `rest_implementation.md`. All SQL and error examples below come from real runs.

**How to use it:** read parts 1–4 once. Then follow the learning plan in part 8, with the code open.

1. [What was built](#1-what-was-built)
2. [Words you need](#2-words-you-need)
3. [What happens when the program starts](#3-what-happens-when-the-program-starts)
4. [Follow real requests](#4-follow-real-requests)
5. [Each milestone: the idea and why](#5-each-milestone-the-idea-and-why)
6. [Annotations in one table](#6-annotations-in-one-table)
7. [Experiments: break it and see](#7-experiments-break-it-and-see)
8. [Learning plan](#8-learning-plan)
9. [Defense questions](#9-defense-questions)
10. [Honest notes: limits and differences](#10-honest-notes-limits-and-differences)
11. [Login and roles](#11-login-and-roles)

---

## 1. What was built

**What:** a second program. It listens on port 8080, receives HTTP requests, and reads or writes the same MySQL
database as your desktop app.

**Why:** the Android app can't open your JavaFX program, and it should not talk to MySQL directly. It sends HTTP
requests to this service.

**How:**

```
Android / api-demo.http / browser
        │  HTTP + JSON
        ▼
controller    reads URL and JSON, calls ONE service method, picks the status code
        ▼
service       rules, checks, transaction, entity -> DTO
        ▼
repository    interface; Spring writes the SQL
        ▼
MySQL pet_registry  ◄── JavaFX desktop app (JDBC)
```

| Folder | Contents | Closest thing you know |
| --- | --- | --- |
| `controller/` | HTTP endpoints | Express route handlers, Go `http.HandlerFunc` |
| `service/` | business rules | your desktop `service` package |
| `repository/` | database access | your desktop `repo` interfaces, but without writing the JDBC class |
| `entity/` | one class per table | your desktop `model` package |
| `dto/` | shapes of the JSON | TypeScript `interface` for a request or response |
| `exception/` | errors and how they become JSON | an error-handling middleware |
| `security/` | login token, the check before every request | an Express auth middleware |

### Check it yourself

1. XAMPP → MySQL **Start**. The database must exist (`docs/schema.sql`).
2. In `pet-registry-api`: `mvnw.cmd spring-boot:run` (or run `PetRegistryApiApplication` in IntelliJ).
3. Open `api-demo.http` and run the requests **from top to bottom**. Later requests use ids saved by earlier ones.
4. Watch the console. Each `Hibernate: ...` line is one SQL statement.

Note: the demo requests **write** to `pet_registry`. They delete the demo owner, caretaker and pet again, but the
reservations they create stay. To start clean, import `schema.sql` again (it **erases** the database first).

---

## 2. Words you need

| Word | One plain sentence |
| --- | --- |
| **HTTP request** | A message with a method (`GET`, `POST`...), a path, headers and sometimes a body. |
| **REST** | A style where the URL names a thing (`/api/owners/7`) and the method says what to do with it. |
| **JSON** | Text format for data, the same as in TypeScript. |
| **Endpoint** | One method + path that the server answers. |
| **Spring Boot** | A framework that creates your objects, starts a web server and connects them. |
| **Tomcat** | The web server inside the program; it accepts the network connections. |
| **Bean** | An object that Spring creates and keeps (usually one per class). |
| **Dependency injection** | Spring passes beans into your constructor, so you never write `new OwnerService(...)`. |
| **Annotation** | A label like `@Service` that Spring or Hibernate reads and acts on. It does nothing by itself. |
| **JPA / Hibernate** | JPA is the rules for mapping classes to tables; Hibernate is the library that does it. |
| **Entity** | A class whose objects are rows of a table. |
| **Repository** | An interface for loading and saving entities. |
| **DTO** | A small class used only to move data in or out; here a Java `record`. |
| **record** | A short Java class with read-only fields, like a Go struct you don't change. |
| **Transaction** | A group of SQL changes that all happen, or none. |
| **Lazy loading** | Hibernate loads a related row only when you first use it. |
| **Proxy** | A stand-in object that does extra work and then calls the real one. |

---

## 3. What happens when the program starts

`main` has one line: `SpringApplication.run(...)`. Behind it:

1. `@SpringBootApplication` tells Spring to search this package and the packages below it.
2. It finds classes marked `@RestController`, `@Service`, `@Component`, `@RestControllerAdvice`.
3. It reads `application.properties` and prepares database connections.
4. Hibernate reads the `@Entity` classes and learns which class matches which table.
5. For every repository **interface**, Spring Data builds a class in memory that implements it. It also reads your
   method names (`countByOwnerId`) and `@Query` texts. A wrong name or query stops the start.
6. Spring creates the beans in the order they need each other. Example:
   `OwnerController` needs `OwnerService`, which needs three repositories and `UserRules`. So those come first.
7. Tomcat starts: `Tomcat started on port 8080`.

You wrote no `new` for any of these. In Go you would build this chain by hand in `main`.

**Why constructor injection:** the fields can be `final`, and you see in one place what a class needs.

`spring.jpa.hibernate.ddl-auto=none` is important: Hibernate must **never** create or change tables. The desktop
app's `schema.sql` owns them.

---

## 4. Follow real requests

### 4.1 Create an owner: `POST /api/owners`

```
1. Tomcat receives the bytes and gives the request to Spring on one thread.
2. Spring matches POST + /api/owners  ->  OwnerController.create
3. Jackson (the JSON library) builds an OwnerRequest record from the body.
4. @Valid runs the checks written on the record (@NotBlank, @Pattern...).
     fails -> MethodArgumentNotValidException -> ApiExceptionHandler -> 400. Your method never runs.
5. Controller calls ownerService.create(body).
6. The call goes through a proxy, because of @Transactional: it opens a transaction.
7. check(): is the username or e-mail taken? is the password long enough?
     errors -> InvalidInputException -> transaction rolls back -> 400
8. A new PetOwner object is filled. The password is hashed with BCrypt.
9. repository.save(owner) -> INSERT. MySQL returns the new id.
10. OwnerResponse.from(owner) copies the data into a record.
11. The method ends -> the proxy commits.
12. Controller answers 201 with header Location: /api/owners/10. Jackson turns the record into JSON.
```

The SQL that really ran:

```sql
select id from users where username=? limit ?
select id from users where email=? limit ?
insert into users (blocked,created_at,email,...,address,role) values (?,?,?,...,'PET_OWNER')
```

Notice:
- `?` means a prepared statement. Values are sent separately, so SQL injection is not possible here.
- You never set `role`. Hibernate adds `'PET_OWNER'` because of `@DiscriminatorValue`.
- `created_at` comes from the `@PrePersist` method in `User`.

### 4.2 Change an owner: `PUT /api/owners/10`

```sql
select ... from users where role='PET_OWNER' and id=?      -- find(id)
select id from users where username=? and id<>? limit ?    -- taken by SOMEBODY ELSE?
select id from users where email=? and id<>? limit ?
update users set blocked=?, created_at=?, email=?, ... where id=?
```

`OwnerService.update` **never calls `save()`**. Where does the `UPDATE` come from?

- An entity loaded inside a transaction is **managed**: Hibernate remembers its original values.
- You call setters.
- At commit, Hibernate compares old and new values. Something changed, so it writes an `UPDATE`.

This is called **dirty checking**.

The password: the request had no password, so `UserRules.apply` skipped `setPasswordHash`. The old hash stays.

### 4.3 A refused request: `POST /api/owners` with `{}`

No SQL at all. Step 4 fails, and the answer is:

```json
{"status":400, "title":"Bad Request", "detail":"Neteisingi duomenys",
 "fields":{"username":"Įveskite prisijungimo vardą", "email":"Įveskite el. paštą",
           "firstName":"Įveskite vardą", "lastName":"Įveskite pavardę"}}
```

`password` is missing from this list. It is checked in step 7, and step 7 never ran (see part 10).

### 4.4 Change a status: `PATCH /api/caretakers/4/reservations/1/status?to=CONFIRMED`

```
4, 1  -> @PathVariable int          "CONFIRMED" -> @RequestParam ReservationStatus (Spring converts it)
service: load reservation 1
         is caretaker 4 assigned to it?        no -> 404
         is the target CANCELLED?              yes -> 409 (only the owner may cancel)
         status.canTransitionTo(target)?       no -> 409
         reservation.setStatus(target)
         build ReservationResponse             (loads owner, pet, service, caretaker)
commit:  UPDATE reservations ...
```

```sql
select ... from reservations where id=?
select ... from users where role='PET_OWNER' and id=?     -- lazy: needed for ownerName
select ... from pets where id=?                           -- lazy: petName
select ... from services where id=?                       -- lazy: serviceTitle
select ... from users where role='CARETAKER' and id=?     -- lazy: caretakerName
update reservations set ..., status=? where id=?
```

The ownership check `getCaretaker().getId()` needed no query: the id is already in the reservation row.

### 4.5 Delete an owner: `DELETE /api/owners/{id}`

```sql
select ... from users where role='PET_OWNER' and id=?
select count(id) from reservations where owner_id=?       -- the delete rule
select ... from pets where owner_id=?                     -- owner.getPets()
delete from pets where id=?                               -- once per pet (none in the run that was logged)
delete from users where id=?
```

Count > 0 → `BusinessRuleException` → 409, nothing is deleted. Pets are deleted first, because of the foreign key.
All of it is one transaction: if the last delete failed, the pets would come back.

### 4.6 List services: `GET /api/services`

One query finds the services. Then, **for each service**, extra queries load its species and sizes (and the company,
the first time it appears). 5 services caused 1 + 12 queries. This is the **N+1 problem**. It is fine for a lab
database. A larger system would load them together (`JOIN FETCH` or batch loading).

---

## 5. Each milestone: the idea and why

Read each step with `git show <hash>`. Every commit is small.

| Step | Commits | What to understand |
| --- | --- | --- |
| R1 | `ac2b157` | An endpoint can return HTML or JSON; `produces` sets the `Content-Type`. `htmlEscape` stops database text from becoming HTML (XSS). |
| R2 | `2a06918` `a152b66` `51477e2` | Table ↔ class mapping. Repositories. |
| R3 | `e8cd014` | Services throw exceptions; one class turns them into status codes. |
| R4 | `8fd65c6` `12ebee7` `389449b` | The full CRUD pattern. **Learn this one best.** |
| R5 | `b860cbc` `46d0dc5` | Nested URL `/owners/{ownerId}/pets`. Enum as a parameter. |
| R6 | `7af2d98` `d34f097` | Same pattern, plus an optional relation (`companyId`). |
| R7 | `13ae384` `bdbeedd` `0178853` | Login with BCrypt. A query with optional filters. |
| R8 | `a077de9` `5bcede8` `dc92948` `eca017d` | Server-side values, status rules, "does this belong to you?" |
| R9 | `7a59207` `f5b6cce` | Demo file and README. |

### Mapping choices (R2)

- **One table, four user classes** (`SINGLE_TABLE`): the `role` column decides the class. All four are mapped even
  though the API serves two, because loading any user must produce some class.
- **`CareService`** instead of `Service`: the name `Service` clashes with `@Service`. `@Table(name = "services")`.
- **`@Enumerated(STRING)`**: stores `"DOG"`. The default stores a number, which the desktop app can't read.
- **`@ElementCollection`**: species and sizes are simple values kept in their own tables.
- **`mappedBy`** (`PetOwner.pets`, `Company.caretakers`): the other side of a relation; it adds no column.

### Why DTOs and not entities (R3–R4)

- An entity has `passwordHash`. A DTO simply doesn't have that field.
- Entities point at each other (`owner → pets → owner → ...`), so JSON conversion would loop.
- Request DTOs limit what a client can change. `OwnerRequest` has no `blocked` or `role`.

### Why filters look like `(:text IS NULL OR ...)` (R4)

One query serves every combination. If a parameter is `null`, its condition is true for every row.

### Server-side values (R8)

The client sends `petId`, `serviceId`, `caretakerId`, `start`. The server calculates `end`, `price`, `status`.
A test sent `"price":0.01`; it was ignored, because the request record has no such field.

### Status rules (R8)

`ReservationStatus.canTransitionTo` holds the general table. The service adds **who**: an owner can only cancel;
a caretaker can do everything except cancel.

| Who | From | To |
| --- | --- | --- |
| Owner | PENDING, CONFIRMED | CANCELLED |
| Caretaker | PENDING | CONFIRMED, REJECTED |
| Caretaker | CONFIRMED | IN_PROGRESS |
| Caretaker | IN_PROGRESS | COMPLETED |

### Status codes

| Code | Meaning here | Comes from |
| --- | --- | --- |
| 200 | OK | normal return |
| 201 | created | `ResponseEntity.created(...)` |
| 204 | deleted, no body | `@ResponseStatus(NO_CONTENT)` |
| 400 | your data is wrong | validation, `InvalidInputException`, bad JSON or parameter |
| 401 | wrong username or password | `AuthService` |
| 403 | blocked, or wrong role | `AuthService` |
| 404 | no such object (or not yours) | `NotFoundException` |
| 409 | a rule refuses it | `BusinessRuleException`, database constraint |

---

## 6. Annotations in one table

| Annotation | What Spring or Hibernate does |
| --- | --- |
| `@SpringBootApplication` | Starting point; searches for beans from this package down. |
| `@RestController` | Bean whose return values become the response body. |
| `@Service`, `@Component` | Plain beans. The two names differ only in meaning. |
| `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` | Connect a method + path to a Java method. |
| `@PathVariable` | Takes a part of the path: `/owners/{id}`. |
| `@RequestParam` | Takes a value after `?`. |
| `@RequestBody` | Builds an object from the JSON body. |
| `@Valid` | Runs the checks on that object. |
| `@NotBlank`, `@NotNull`, `@Size`, `@Pattern`, `@Min`, `@Max`, `@Positive`, `@Future`, `@PastOrPresent` | The checks. |
| `@DateTimeFormat` | How to read a date from the URL. |
| `@ResponseStatus` | Fixed status code. |
| `@RestControllerAdvice`, `@ExceptionHandler` | Catch exceptions from all controllers. |
| `@Transactional` | Open a transaction, commit at the end, roll back on a `RuntimeException`. |
| `@Entity`, `@Table`, `@Id`, `@GeneratedValue`, `@Column` | Class ↔ table, field ↔ column. |
| `@ManyToOne`, `@OneToMany` | Relations between entities. |
| `@Inheritance`, `@DiscriminatorColumn`, `@DiscriminatorValue` | Several classes in one table. |
| `@Enumerated`, `@ElementCollection`, `@CollectionTable`, `@JoinColumn` | Enum and value-list mapping. |
| `@PrePersist` | Run a method just before the `INSERT`. |
| `@Query`, `@Param` | Write your own query (JPQL: class and field names). |

---

## 7. Experiments: break it and see

For each: **predict first**, change the code, restart, send the request, compare. Then undo with
`git checkout -- pet-registry-api/src` (this removes **all** uncommitted changes in that folder).
All three were tried; the results below are what happened.

**A. Dirty checking.** In `OwnerService`, delete `@Transactional` above `update`. Send a `PUT` that changes the
first name of owner 7, then look at the table in phpMyAdmin.

<details><summary>Result</summary>

200, and the response shows the new name. The database still has the old one. The method now uses the class setting
`readOnly = true`, so Hibernate never writes the change. The response lies. That is why this bug is dangerous.
</details>

**B. Lazy loading.** In `CatalogService`, delete the `@Transactional` line above the class. Send `GET /api/services/2`.

<details><summary>Result</summary>

500. The console shows `LazyInitializationException`. The repository call finished and closed its database session.
Then `ServiceResponse.from` asked for the company, and there was no session to load it. (`open-in-view=false` means
the session is not kept open for the whole request.)
</details>

**C. Validation.** In `OwnerController.create`, delete `@Valid`. Send `{"password":"Slaptazodis1"}`, then `{}`.

<details><summary>Result</summary>

First: **409** with a confusing message. No check noticed the missing username, so the database refused the `INSERT`
(`NOT NULL`). Second: 400 that names only `password`. The annotations on the record do nothing without `@Valid`.
</details>

---

## 8. Learning plan

Do one session at a time. A session is done when you can say the "you can explain" line without reading.

| # | Do this | You can explain |
| --- | --- | --- |
| 1 | Run the whole `api-demo.http`. For 5 requests, say the status code before you look. | what each status code means |
| 2 | Open `schema.sql` next to `entity/`. Match every column to a field. | how one table becomes several classes |
| 3 | Read `PetRegistryApiApplication`, then part 3 here. Draw who needs whom. | what a bean is and who creates it |
| 4 | Set a breakpoint in `OwnerController.create` and in `OwnerService.create`. Run in Debug mode. Step through. | part 4.1, step by step |
| 5 | Run experiments A, B, C. | transactions, dirty checking, lazy loading, `@Valid` |
| 6 | **Rebuild:** on a new Git branch, delete `OwnerController` and `OwnerService`, and write them again from the endpoint table. Compare with `git diff main`. | the CRUD pattern |
| 7 | Compare `PetService` and `CaretakerService` with `OwnerService`. List the differences. | why each difference exists |
| 8 | Read `ReservationService`. For each `if`, send a request that triggers it. | all booking rules |
| 9 | **Your own feature:** add an optional `search` parameter (pet name) to `GET /api/owners/{ownerId}/pets`. | that you can change it, not only read it |

For session 6: `git switch -c practice`, and later `git switch main`.

**A good test of understanding:** pick any request and say, without the code open, which classes it passes through,
which SQL runs, and which errors are possible.

---

## 9. Defense questions

Try to answer, then open.

<details><summary>You have no class that implements <code>PetRepository</code>. How does it work?</summary>

At startup Spring Data creates an object that implements the interface. Basic methods come from `JpaRepository`;
the others are built from the method name or the `@Query` text.
</details>

<details><summary>Why is the rule check in the service and not in the controller?</summary>

The controller only deals with HTTP. The rule belongs to the business logic, runs inside the transaction, and works
the same if another controller calls the service.
</details>

<details><summary>Owner 8 tries to cancel owner 7's reservation. What happens, and why 404 and not 403?</summary>

The service compares the reservation's owner id with the id in the URL and throws `NotFoundException`. A 404 does not
reveal that the reservation exists.
</details>

<details><summary>Is that secure?</summary>

Now yes, in the way that matters here. Before the login was added, the client chose the id in the URL, so it could
simply write 7. Now every request carries a signed token. The server finds the user from the token (not from the URL)
and the checks use that user. Writing 7 in the URL while logged in as owner 8 gives 403 or 404. See part 11.
</details>

<details><summary>What happens if saving fails halfway through deleting an owner?</summary>

The method is one transaction. A `RuntimeException` makes the proxy roll back, so the pets are not lost.
</details>

<details><summary>Why does the login give the same message for a wrong username and a wrong password?</summary>

Otherwise anyone could find out which usernames exist.
</details>

<details><summary>Why BCrypt, and why the same library as the desktop app?</summary>

Only a slow, salted hash is stored, never the password. Both programs read the same `password_hash` column, so they
must use the same format. A check showed that a password set through the API works with the desktop's BCrypt call.
</details>

<details><summary>Why is the price copied into the reservation?</summary>

If the company changes the service price later, old bookings keep the agreed price.
</details>

<details><summary>Why are the rules written twice (desktop and API)?</summary>

They are two separate programs writing to one database, so both must refuse the same things. The cost: a rule change
must be made in two places.
</details>

<details><summary>Which parts of your URL are <code>@PathVariable</code>, <code>@RequestParam</code>, <code>@RequestBody</code>?</summary>

In `PATCH /api/caretakers/4/reservations/1/status?to=CONFIRMED`, `4` and `1` are path variables and `to` is a request
parameter. In `POST /api/owners`, the JSON is the request body. Section 2 of `api-demo.http` shows one of each.
</details>

---

## 10. Honest notes: limits and differences

### Differences from the plan

- The package is `com.example.petregistryapi` (the one your project already had), not `com.example.petregistry.api`.
- Added beyond the plan's code: length limits matching the column sizes; the class `UserRules` (checks shared by
  owners and caretakers); error handlers for database constraints, login errors and a missing URL parameter.
- Validation runs in **two stages**: first the annotations, then the service checks. So one answer does not always
  list every problem. Example: `{}` does not mention the password; a booking with a past date does not yet report a
  wrong pet. The plan designed it this way, although it also says "all errors at once".

### Known limits

- **Security is simple on purpose** (part 11): a signed token, no refresh tokens, no logout (a token works until it
  expires, or until the user is blocked or deleted), no limit on wrong passwords, no HTTPS. Fine for a lab, not for
  a real service.
- Anybody who is logged in can read the caretaker list, and it includes the caretaker's username, e-mail and phone,
  also for blocked caretakers. A smaller DTO would be better.
- Nothing stops two bookings for the same caretaker at the same time (the desktop app doesn't either).
- Two status changes at exactly the same moment are not protected; the later one wins.
- `PUT` replaces the whole object: a field you leave out is emptied. Example: no `companyId` makes a caretaker
  independent. Only the password is kept when blank.
- At startup Hibernate warns that database version `5.5.5` is not supported. The MySQL driver misreads XAMPP's
  MariaDB version. Every tested request worked, and the warning was left as it is.

### What was and was not tested

- **Tested:** every request in `api-demo.http` (59, run twice, status codes compared, no password hash in any
  answer) with a script; error cases with `curl`; the project's startup test.
- **Cross-system:** the desktop app's own service and JDBC code read an owner, pet, caretaker and reservation created
  through the API, then changed the owner's phone, and the API showed the change.
- **Not tested:** clicking through the desktop window, running the `.http` file inside IntelliJ, and anything from
  Android.
- All tests used a temporary database, so your `pet_registry` data was not changed.

### Added after R9 (part 11)

The API now has the same capabilities as the desktop app, and a login with roles. Tested with a script that calls the
real HTTP endpoints as every role (350 checks, all passed), and by running every request of `api-demo.http`.
Not tested: Android, and clicking in the desktop window.

Differences from the desktop app, on purpose:
- The desktop app has no login, so every window user is "administrator". The API has four roles (see the README table).
- A caretaker can only be **hired** by a company if they have no company. The desktop list shows only free
  caretakers; the API makes this a rule.
- An administrator can't delete or block their own account (otherwise the last administrator could lock everybody out).
- Booking now also checks that the service's **company is active** (before, only the service status was checked).
- The average rating is calculated by the database when you ask, not kept in memory like the desktop app does.

### Still your task

The plan says "vairuotojas ir klientas" comes from a template task. This project maps **klientas = pet owner** and
**vairuotojas = caretaker**. Confirm this with your lecturer.

---

## 11. Login and roles

**What:** every request (except login, register and health) must prove who is calling. The server then allows or
refuses the action by the caller's **role**: ADMIN, COMPANY_MANAGER, CARETAKER or PET_OWNER.

**Why:** without it, any client could call any endpoint and write any id in the URL.

### How a request travels now

```
POST /api/auth/login  {username, password}
   AuthService: find user, BCrypt check, blocked?  ->  TokenService.issue(userId)  ->  { token, role, ... }

GET /api/reservations      Authorization: Bearer <token>
   1. AuthInterceptor.preHandle       runs BEFORE the controller (like Express middleware)
        TokenService.verify(token)    signature OK? not expired?  -> userId
        AuthService.authenticate      loads the user from the DATABASE: exists? blocked? -> AuthUser(id, role, companyId)
        bad at any step               -> 401 (blocked -> 403); the controller never runs
   2. AuthUserResolver               puts that AuthUser into the controller parameter  "AuthUser actor"
   3. controller                     passes actor to the service
   4. service                        actor.requireAdmin() / role switch / "is this MY reservation?"  -> 403 or 404
```

### The pieces (all in `security/`, no new library)

| Class | Job |
| --- | --- |
| `TokenService` | Makes `base64(userId:expiry).base64(signature)`. The signature is HMAC-SHA256 with a secret key, so a client can't change the user id. |
| `AuthInterceptor` | The "middleware": reads the header, rejects bad requests. |
| `AuthUserResolver` | Lets a controller method declare `AuthUser actor` and have it filled in. |
| `WebConfig` | Says which URLs the interceptor guards (`/api/**`, except login, register, health). |
| `AuthUser` | A small record: id, role, companyId. Has helpers like `requireAdmin()` and `managesCompany(id)`. |

### Four ideas to understand

1. **The role is not inside the token.** The token only says "user 7". The role comes from the database on every
   request. Cost: one extra query per request. Gain: block a user, and their token stops working at once.
2. **The rules live in the service, not in the controller.** Rules like "only the manager of THIS company" need data,
   so they cannot be a simple annotation. Every service method starts with its check.
3. **403 or 404?** 403 = "you are logged in but your role may not do this". 404 = "this thing is not yours", used for
   somebody else's reservation or pet, so the answer does not reveal that it exists.
4. **A role limits what you SEE, not only what you change.** The same `GET /api/reservations` gives an owner their own
   reservations, a caretaker the assigned ones, a manager those of their company's services, and an admin all. The
   service passes the limit into the SQL query as a parameter (`ownerId`, `caretakerId`, `companyId`).

### Check it yourself

1. Run `api-demo.http` from the top. Look at section 2: six logins save six tokens.
2. Send `GET /api/users` with the owner's token → 403. With the admin's token → 200.
3. Block a user (`PATCH /api/users/{id}/blocked?value=true`) and use that user's old token → 403 right away.
4. In the console, find the `select ... from users where id=?` that runs before each request (that is `authenticate`).

<details><summary>Why is the token not stored in the database?</summary>

It does not need to be. The server can check the signature with its secret key, so it keeps no list of tokens. The
cost: the server can't log one token out (no "logout"); a token lives until it expires. Blocking the user works,
because the user is checked on every request.
</details>

<details><summary>Why does a manager's <code>PUT /api/companies/2</code> give 403, but an owner's <code>GET /api/reservations/2</code> of someone else's give 404?</summary>

Company 2 is not secret: everybody can read it. The manager only lacks the right to change it, so 403 is honest. A
reservation is private data: 404 does not confirm that reservation 2 exists.
</details>

<details><summary>What if two caretakers share one username?</summary>

They cannot: `username` is `UNIQUE` in the database, and `UserRules.check` also checks it before saving, so the client
gets a readable 400 and not a raw database error.
</details>


## 12. New in the last step: calendar, search, messages, report, comments

Short map (the endpoint list is in `docs/README.md`, requests in `api-demo.http`):

- **Calendar rules** live in `AvailabilityService`: a time is free when it is inside the working hours, not in a break,
  not in a vacation, and fewer animals than the caretaker's maximum are booked. Booking, editing and assigning a
  caretaker all call it, so the rules cannot be skipped.
- **Privacy (requirement 3):** `CaretakerService.toResponse` decides which answer a caller gets. Contact data goes only to the
  admin, the caretaker himself, and the manager of his company.
- **Comment threads** have no depth limit. The tree is built in a loop, not by recursion, and a branch is deleted in
  code (MySQL stops a cascade after 15 levels).
- **Uploads:** the file type is checked by its first bytes (not by the name the client sends), and the size is limited.
- **Limits:** no push messages (the app asks again every few seconds); photos are on the server disk, not in the database.
