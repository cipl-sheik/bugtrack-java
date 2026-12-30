$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$published = @(
  "bugtracking",
  "bugtracking-servlet-jakarta",
  "bugtracking-spring-jakarta",
  "bugtracking-spring-boot-jakarta",
  "bugtracking-spring-boot",
  "bugtracking-android",
  "bugtracking-android-core",
  "bugtracking-android-ndk"
)

Get-ChildItem $root -Directory | Where-Object {
  $_.Name -like "bugtracking*" -and ($published -notcontains $_.Name)
} | ForEach-Object {
  $main = Join-Path $_.FullName "src\main"
  if (-not (Test-Path $main)) { return }
  Get-ChildItem $main -Recurse -File | Where-Object {
    $_.Extension -match "\.(java|kt|xml|imports|properties)$"
  } | ForEach-Object {
    $content = [IO.File]::ReadAllText($_.FullName)
    $updated = $content.Replace("com.ciplnew.bugtracking", "com.ciplnew.bugtracking")
    $updated = [regex]::Replace($updated, "\bBugTrack", "BugTrack")
    $updated = $updated.Replace("IBugTrack", "IBugTrack")
    $updated = $updated.Replace("IBugTrack", "IBugTrack")
    if ($updated -ne $content) {
      [IO.File]::WriteAllText($_.FullName, $updated)
    }
  }
}

# Nested opentelemetry modules
$otel = Join-Path $root "bugtracking-opentelemetry"
if (Test-Path $otel) {
  Get-ChildItem $otel -Recurse -File | Where-Object {
    $_.FullName -match "\\src\\main\\" -and $_.Extension -match "\.(java|kt)$"
  } | ForEach-Object {
    $content = [IO.File]::ReadAllText($_.FullName)
    $updated = $content.Replace("com.ciplnew.bugtracking", "com.ciplnew.bugtracking")
    $updated = [regex]::Replace($updated, "\bBugTrack", "BugTrack")
    $updated = $updated.Replace("IBugTrack", "IBugTrack")
    if ($updated -ne $content) {
      [IO.File]::WriteAllText($_.FullName, $updated)
    }
  }
}
