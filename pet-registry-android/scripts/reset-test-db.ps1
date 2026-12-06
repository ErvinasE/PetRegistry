# Creates (or resets) the TEST database "pet_registry_androidtest" in the XAMPP MySQL.
# It is a copy of docs/schema.sql with only the database name changed, so the real "pet_registry" is never touched.
# Run it before a full test run: the tests add pets, reservations, messages ... to this database.
$ErrorActionPreference = 'Stop'
$root   = Resolve-Path "$PSScriptRoot\..\.."
$mysql  = 'C:\xampp\mysql\bin\mysql.exe'
$schema = Get-Content "$root\docs\schema.sql" -Raw -Encoding UTF8
# change the name only in the three lines that DROP / CREATE / USE the database
$schema = $schema -replace '(?m)^(DROP DATABASE IF EXISTS |CREATE DATABASE |USE )pet_registry\b', '$1pet_registry_androidtest'
$tmp = Join-Path $env:TEMP 'pet_registry_androidtest.sql'
[IO.File]::WriteAllText($tmp, $schema, (New-Object Text.UTF8Encoding($false)))
cmd /c "`"$mysql`" -u root --default-character-set=utf8mb4 < `"$tmp`""
if ($LASTEXITCODE -ne 0) { throw 'mysql failed. Is XAMPP MySQL running?' }
Write-Host 'Test database pet_registry_androidtest is ready (demo data, see docs/demo-accounts.txt).'
