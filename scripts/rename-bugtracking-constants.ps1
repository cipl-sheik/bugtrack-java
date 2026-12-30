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
    $updated = $content.Replace("BUGTRACK", "BUGTRACK")
    if ($updated -ne $content) {
      [IO.File]::WriteAllText($_.FullName, $updated)
    }
  }
}
