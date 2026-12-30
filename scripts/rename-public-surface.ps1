$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$modules = @(
  "bugtracking",
  "bugtracking-servlet-jakarta",
  "bugtracking-spring-jakarta",
  "bugtracking-spring-boot-jakarta",
  "bugtracking-spring-boot",
  "bugtracking-android",
  "bugtracking-android-core",
  "bugtracking-android-ndk"
)

function Rename-BugTrackTokens([string]$text) {
  $text = $text.Replace("com.ciplnew.bugtracking", "com.ciplnew.bugtracking")
  $text = $text.Replace("com/ciplnew/bugtracking", "com/ciplnew/bugtracking")
  $text = [regex]::Replace($text, "\bBugTrack", "BugTrack")
  return $text
}

foreach ($module in $modules) {
  $main = Join-Path $root "$module\src\main"
  if (-not (Test-Path $main)) { continue }

  Get-ChildItem $main -Recurse -File | Where-Object {
    $_.Extension -match "\.(java|kt|xml|imports|properties)$" -or $_.Name -eq "AutoConfiguration.imports"
  } | ForEach-Object {
    $content = [IO.File]::ReadAllText($_.FullName)
    $updated = Rename-BugTrackTokens $content
    if ($updated -ne $content) {
      [IO.File]::WriteAllText($_.FullName, $updated)
    }
  }

  Get-ChildItem $main -Recurse -File | Where-Object { $_.Name -like "BugTrack*" } | ForEach-Object {
    $newName = $_.Name -replace "^BugTrack", "BugTrack"
    Rename-Item $_.FullName $newName
  }

  $oldPkg = Join-Path $main "java\com\ciplnew\bugtracking"
  $newPkg = Join-Path $main "java\com\ciplnew\bugtracking"
  if (Test-Path $oldPkg) {
    New-Item -ItemType Directory -Force -Path (Split-Path $newPkg) | Out-Null
    if (Test-Path $newPkg) {
      Copy-Item "$oldPkg\*" $newPkg -Recurse -Force
      Remove-Item $oldPkg -Recurse -Force
    } else {
      Move-Item $oldPkg $newPkg
    }
  }

  $oldAndroid = Join-Path $main "java\com\ciplnew\bugtracking"
  # already moved if present under java
}
