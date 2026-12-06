# Pet Registry — Android app

The phone app of Pet Registry. It is for **pet owners** and **caretakers** only. Administrators and company
managers use the desktop program (the app tells them so and does not log them in).

The app talks to the REST API (`pet-registry-api`) over HTTP. It has **no database of its own**: everything is
stored in the same XAMPP MySQL database that the desktop program uses.

```
phone/emulator app  --HTTP/JSON-->  REST API (Spring Boot)  --JPA-->  MySQL (XAMPP)  <--JPA--  desktop program
```

## What the app does

| Area | Owner | Caretaker |
|---|---|---|
| Login, register (owner), profile, logout | yes | login, profile, logout |
| My pets: add, edit, delete | yes | – |
| Search services: filters, sorting, distance from the device, free time on a date | yes | – |
| Book a service: pet, caretaker, free time (chips) | yes | – |
| Reservations: list, status filter, detail, edit/cancel while PENDING | yes | list, confirm, reject, start, complete |
| Messages (chat) per reservation, unread numbers + badge on the tab | yes | yes |
| Service report: actions, fed, walk distance, photos (camera/gallery), incidents | read only | write |
| Reviews after COMPLETED (1–5, one per person) | caretaker + company | owner (+ pet behaviour) |
| Public profile: rating, reviews, comment tree with replies (any depth) | yes | yes |
| Calendar: work days/hours, breaks, how many animals at once, time off, day view | – | yes |

The UI text is Lithuanian (`app/src/main/res/values/strings*.xml`).

## How the code is organised

Package `com.example.petregistry.android`:

| Package | What is inside |
|---|---|
| `ui` | Fragments (screens). One `MainActivity` shows them. They never build URLs. |
| `net` | `ApiService` (Retrofit interface), `ApiClient` (OkHttp + Gson), `Backend` (what the screens call), `SessionStore` (saved login), `ApiError`. |
| `model` | `Dto` — plain classes that match the JSON of the API (like the Java records in the API). |

Flow: `Fragment → Backend → ApiClient/ApiService → REST API`. The same idea as the desktop program
(`controller → service → repository`): screens do not know about HTTP, the network code does not know about views.

Important choices (and why):

- **Java, not Kotlin** — the rest of the project is Java.
- **ViewBinding** instead of `findViewById` — the compiler checks the ids.
- **One Activity + Fragments**, tabs by role (`menu_bottom_owner.xml`, `menu_bottom_caretaker.xml`).
- **Retrofit + OkHttp + Gson.** An interceptor adds `Authorization: Bearer <token>`. A `401` answer with a saved token
  clears the login and goes to the login screen. Errors of the API (`detail`, `fields`) are shown to the user; for forms
  the `fields` messages appear under the matching input.
- **Date/time:** `java.time` with Gson adapters (`net/Json`). The API uses local date-times without zone.
- **Token storage:** `SharedPreferences` in plain text. Simple, and fine for a course project on an emulator. A real
  product should use an encrypted store (Android Keystore).
- **Photos:** `Glide` with the token header; taken with the camera (`FileProvider`) or chosen from the gallery, shrunk to
  at most 1600 px and sent as `multipart/form-data`.
- **Location:** the fused location of Google Play services, asked once when the user switches on "distance". The
  emulator position (Extended controls → Location) is used.
- **Rotation:** the search filters live in a `ViewModel` and survive turning the phone. Other screens simply load again.
- **Plain HTTP** is allowed only for `10.0.2.2`, `localhost` and `127.0.0.1` (`network_security_config.xml`), not for the
  whole internet.

## Build and run

1. Start **XAMPP MySQL**, import `docs/schema.sql` (it creates `pet_registry` with demo data).
2. Start the API: run `PetRegistryApiApplication` (port 8080).
3. Open the folder `pet-registry-android` in Android Studio and run the `app` on an emulator
   (API 26 or newer; the tests ran on a Pixel-like phone with Android 17 / API 37).
4. The emulator reaches your PC as **`http://10.0.2.2:8080/`**. That address is the default. It can be changed on the
   login screen with the button **Serveris** (needed for a real phone: use the PC's LAN IP and open port 8080 in the
   firewall).
5. Log in with a demo account from `docs/demo-accounts.txt`, for example `anna` (owner) or `tomas` (caretaker),
   password `Slaptazodis1`.

Command line: `gradlew.bat assembleDebug` (the Android Studio JDK is enough: set `JAVA_HOME` to
`C:\Program Files\Android\Android Studio\jbr`).

## Tests

### 1. Unit tests (no emulator)

```
gradlew.bat testDebugUnitTest
```

JUnit + MockWebServer. They check the JSON adapters, the error parsing, the Bearer header, the 401 handling, every
endpoint path/method, and the search filter logic (`SearchViewModel`).

### 2. UI tests (Espresso, on the emulator)

They tap through the real screens against a real API **with a separate test database**, so your real data is never
changed.

```
# 1. XAMPP MySQL is running.
# 2. Once (and again when you want clean data): create/reset the TEST database
powershell -File pet-registry-android\scripts\reset-test-db.ps1
# 3. Build the API once, then start the TEST copy of the API on port 8081 (leave the window open)
cd pet-registry-api ; mvn -q -DskipTests package ; cd ..
powershell -File pet-registry-android\scripts\start-test-api.ps1
# 4. Start the emulator, then run the tests
powershell -File pet-registry-android\scripts\run-ui-tests.ps1
```

How it works: the test API listens on **8081**, uses the database `pet_registry_androidtest`, and the script runs
`adb reverse tcp:8081 tcp:8081` so that the app in the emulator reaches it as `localhost:8081`.
Each test prepares its own data by calling the API directly (`Rest.java`) and then checks the screen **and** the server
(for example, after "Cancel" the test asks the API for the new status).

Test classes (`app/src/androidTest/...`):

| Class | What it proves |
|---|---|
| `AuthTest` | wrong password, empty fields, admin/manager refused, tabs per role, logout, register + server messages, expired token, no network |
| `SearchTest` | list, title search, every filter, sorting, filters survive rotation, free-time filter, detail without contact data, distance from the emulator location |
| `PetsTest` | owner sees only own pets; add, edit, delete with confirmation; validation |
| `ReservationsTest` | list, status filter, booking with a free time chip, no free times on a day off, cancel, edit time |
| `CaretakerFlowTest` | confirm → start → complete, reject, report, incident, photos from camera and gallery, owner sees report read-only |
| `ChatTest` | unread number and tab badge, reading marks as read, send, edit, delete, new message arrives while the chat is open |
| `ReviewsTest` | no button before COMPLETED, owner reviews caretaker and company once each, caretaker reviews owner + pet behaviour |
| `CommentsTest` | caretaker profile without contact data, comment, reply, reply to a reply |
| `CalendarTest` | work days, break, capacity, vacation, day view |
| `ProfileTest` | edit own data, server validation under the field, caretaker keeps the company |

Last full run (2026-12-07, clean test database): **34 unit tests and 70 UI tests, 0 failures** (UI run: about 27 minutes).

The test results are in `app/build/reports/androidTests/connected/debug/index.html`.

## Known limits (honest list)

- The token is stored without encryption (see above).
- The chat checks the server every 4 seconds (polling). Push notifications would need Firebase.
- Photos are shown from the server only while the token is valid.
- Only the Lithuanian language is provided.
- Tested on the emulator only; a real phone needs the PC's LAN IP and an open firewall port.
