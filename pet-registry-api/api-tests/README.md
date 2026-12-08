# REST API tests

Plain Node.js scripts (Node 18 or newer, no libraries). They call a **running** API and print `ok` / `FAIL` lines.

| File | What it checks |
| --- | --- |
| `apitest.mjs` | The core API: login, roles, all CRUD, delete rules, statuses, reviews, privacy (about 350 checks) |
| `apitest_new.mjs` | Calendar, search, messages, service report and photos, comment trees (about 280 checks) |
| `apitest_fixes.mjs` | The requirement fixes: service reservation history, caretakers assigned to a service, private reviews about owners, blocked owners, company rating (about 50 checks) |
| `lib.mjs` | Helpers (`call`, `check`, `loginAll`, dates). Used by all tests |

## How to run (always on a TEST database, the tests change and delete data)

1. Start XAMPP MySQL. Create the test database from the schema:
   `sed 's/pet_registry/pet_registry_apitest/g' docs/schema.sql | mysql -u root`
2. Start the API against it (from `pet-registry-api/`):
   `./mvnw spring-boot:run "-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:mysql://localhost:3306/pet_registry_apitest?serverTimezone=Europe/Vilnius"`
3. In another terminal: `node pet-registry-api/api-tests/apitest.mjs`, `node pet-registry-api/api-tests/apitest_new.mjs` and `node pet-registry-api/api-tests/apitest_fixes.mjs`.
   Reset the test database (step 1) before each run: the scripts expect the demo data.

The last line says `ALL OK` or the number of failed checks. Uploaded test photos are deleted by the tests themselves.
