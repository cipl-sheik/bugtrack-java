$ErrorActionPreference = "Stop"
$root = "D:\_MyProjects\non-billable\bugtrack-java"
$keyFile = Join-Path $env:TEMP "bugtrack-java-test.key"
$coreJar = Join-Path $root "bugtracking\build\libs\bugtracking-1.0.0.jar"

function Get-EnvValue([string]$name) {
  $line = Get-Content "D:\_MyProjects\non-billable\bug-tracker\bugtrack-api\.env" | Where-Object { $_ -match "^$name=" } | Select-Object -First 1
  if (-not $line) { return $null }
  return ($line -replace "^$name=", "")
}

# Create a local ingest key without printing it.
$prefixBytes = New-Object byte[] 8
$secretBytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($prefixBytes)
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($secretBytes)
$prefix = -join ($prefixBytes | ForEach-Object { $_.ToString("x2") })
$secret = -join ($secretBytes | ForEach-Object { $_.ToString("x2") })
$fullKey = "btk_${prefix}_${secret}"
$sha = [System.Security.Cryptography.SHA256]::Create()
$hash = -join ($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($secret)) | ForEach-Object { $_.ToString("x2") })

$env:PGPASSWORD = Get-EnvValue "DB_PASSWORD"
$db = Get-EnvValue "DB_DATABASE"
$user = Get-EnvValue "DB_USERNAME"
$psql = "C:\Program Files\PostgreSQL\17\bin\psql.exe"
$projectId = & $psql -h 127.0.0.1 -U $user -d $db -t -A -c "SELECT id FROM projects ORDER BY id LIMIT 1;"
if (-not $projectId) { throw "No local AppRadar project found." }
$sqlFile = Join-Path $env:TEMP "bugtrack-java-test.sql"
@"
INSERT INTO project_api_keys (project_id, name, key_prefix, key_hash, scopes, status)
VALUES ($projectId, 'java-sdk-test', '$prefix', '$hash', '["ingest"]'::jsonb, 'active');
"@ | Set-Content -Path $sqlFile
& $psql -h 127.0.0.1 -U $user -d $db -f $sqlFile | Out-Null
Set-Content -Path $keyFile -Value $fullKey -NoNewline
Write-Host "TEST_KEY_READY"

$env:BUGTRACK_ENABLED = "true"
$env:BUGTRACK_URL = "http://127.0.0.1:8080/api/v1/ingest"
$env:BUGTRACK_KEY = (Get-Content $keyFile -Raw).Trim()
$env:BUGTRACK_ENVIRONMENT = "local"

# Probe ingest with a unique marker first.
$probeId = [guid]::NewGuid().ToString()
$probeBody = "{`"event_id`":`"$probeId`",`"platform`":`"java`",`"exception`":{`"type`":`"JavaProbe`",`"message`":`"java-sdk-probe`"}}"
$probeFile = Join-Path $env:TEMP "bugtrack-probe.json"
Set-Content -Path $probeFile -Value $probeBody -NoNewline
$probeStatus = curl.exe -s -o (Join-Path $env:TEMP "bugtrack-probe-out.json") -w "%{http_code}" -X POST $env:BUGTRACK_URL -H "Content-Type: application/json" -H "X-BugTrack-Key: $($env:BUGTRACK_KEY)" --data-binary "@$probeFile"
Write-Host "PROBE_STATUS=$probeStatus"

# Plain Java uncaught exception
Push-Location (Join-Path $root "test-apps\plain-java")
javac -cp $coreJar PlainJavaCrash.java DownApiCrash.java
$plainOut = Join-Path $env:TEMP "plain-java-out.txt"
$plainErr = Join-Path $env:TEMP "plain-java-err.txt"
$p = Start-Process -FilePath "java" -ArgumentList @("-cp", ".;$coreJar", "PlainJavaCrash") -Wait -PassThru -RedirectStandardOutput $plainOut -RedirectStandardError $plainErr -NoNewWindow
Write-Host "PLAIN_JAVA_EXIT=$($p.ExitCode)"
Start-Sleep -Seconds 2

# Down API must not replace original error
$env:BUGTRACK_URL = "http://127.0.0.1:59999/api/v1/ingest"
$downOut = Join-Path $env:TEMP "down-api-out.txt"
$downErr = Join-Path $env:TEMP "down-api-err.txt"
$d = Start-Process -FilePath "java" -ArgumentList @("-cp", ".;$coreJar", "DownApiCrash") -Wait -PassThru -RedirectStandardOutput $downOut -RedirectStandardError $downErr -NoNewWindow
$downText = (Get-Content $downOut -Raw) + (Get-Content $downErr -Raw)
Write-Host "DOWN_API_EXIT=$($d.ExitCode)"
if ($downText -match "ORIGINAL_ERROR=down-api-original-error") { Write-Host "DOWN_API_ORIGINAL_ERROR_KEPT" } else { Write-Host "DOWN_API_ORIGINAL_ERROR_MISSING" }
Pop-Location

# Restore ingest URL
$env:BUGTRACK_URL = "http://127.0.0.1:8080/api/v1/ingest"

# Verify stored events
$plainCount = & $psql -h 127.0.0.1 -U $user -d $db -t -A -c "SELECT COUNT(*) FROM error_events WHERE exception_type ILIKE '%IllegalStateException%' AND message ILIKE '%plain-java-uncaught-exception-group%';"
Write-Host "PLAIN_JAVA_EVENTS=$plainCount"

Write-Host "PLAIN_AND_DOWN_API_DONE"
