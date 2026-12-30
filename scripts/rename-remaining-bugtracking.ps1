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

foreach ($module in $modules) {
  $main = Join-Path $root "$module\src\main"
  if (-not (Test-Path $main)) { continue }

  Get-ChildItem $main -Recurse -File | Where-Object {
    $_.Extension -match "\.(java|kt|xml|imports|properties)$" -or $_.Name -eq "AutoConfiguration.imports"
  } | ForEach-Object {
    $content = [IO.File]::ReadAllText($_.FullName)
    $updated = $content.Replace("BugTrack", "BugTrack").Replace("bugtracking", "bugtrack")
    if ($updated -ne $content) {
      [IO.File]::WriteAllText($_.FullName, $updated)
    }
  }

  Get-ChildItem $main -Recurse -File | Where-Object { $_.Name -match "BugTrack" } | Sort-Object FullName -Descending | ForEach-Object {
    $newName = $_.Name.Replace("BugTrack", "BugTrack")
    $dest = Join-Path $_.DirectoryName $newName
    if (-not (Test-Path $dest)) {
      Rename-Item $_.FullName $newName
    }
  }
}
