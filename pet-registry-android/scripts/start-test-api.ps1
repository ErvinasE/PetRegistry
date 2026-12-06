# Starts a SECOND copy of the REST API on port 8081, connected to the TEST database.
# The Android UI tests talk to this one, so the real API (port 8080) and the real data are never used.
# Needs: XAMPP MySQL running, the test database (reset-test-db.ps1), and the API jar:
#   cd pet-registry-api ; mvn -q -DskipTests package
$ErrorActionPreference = 'Stop'
$root = Resolve-Path "$PSScriptRoot\..\.."
$jar  = Get-ChildItem "$root\pet-registry-api\target\*.jar" | Where-Object { $_.Name -notlike '*original*' } | Select-Object -First 1
if (-not $jar) { throw 'API jar not found. Run: cd pet-registry-api ; mvn -q -DskipTests package' }
$work = "$root\pet-registry-android\build\testapi"      # the photos of the tests go to ...\uploads
New-Item -ItemType Directory -Force $work | Out-Null
Set-Location $work
java -jar $jar.FullName --server.port=8081 `
  '--spring.datasource.url=jdbc:mysql://localhost:3306/pet_registry_androidtest?serverTimezone=Europe/Vilnius' `
  --app.security.token-secret=android-test-secret-0123456789abcdef `
  --spring.jpa.show-sql=false
