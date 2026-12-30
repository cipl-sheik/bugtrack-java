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

# Remove the recursive wrapper created before the main class rename.
$wrapper = Join-Path $root "bugtracking\src\main\java\com\ciplnew\bugtracking\BugTrack.java"
if (Test-Path $wrapper) {
  $wrapperText = [IO.File]::ReadAllText($wrapper)
  if ($wrapperText -match "BugTrack.init\(\);") {
    Remove-Item $wrapper -Force
  }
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

  Get-ChildItem $main -Recurse -File | Where-Object { $_.Name -like "BugTrack*" } | Sort-Object FullName -Descending | ForEach-Object {
    $newName = $_.Name -replace "^BugTrack", "BugTrack"
    $dest = Join-Path $_.DirectoryName $newName
    if (Test-Path $dest) {
      Remove-Item $_.FullName -Force
    } else {
      Rename-Item $_.FullName $newName
    }
  }

  foreach ($srcRoot in @("java", "kotlin")) {
    $oldPkg = Join-Path $main "$srcRoot\com\ciplnew\bugtracking"
    $newPkg = Join-Path $main "$srcRoot\com\ciplnew\bugtracking"
    if (Test-Path $oldPkg) {
      New-Item -ItemType Directory -Force -Path $newPkg | Out-Null
      Copy-Item "$oldPkg\*" $newPkg -Recurse -Force
      Remove-Item (Join-Path $main "$srcRoot\io") -Recurse -Force
    }
  }
}
