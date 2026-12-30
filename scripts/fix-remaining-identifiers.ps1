$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Get-ChildItem $root -Recurse -File | Where-Object {
  $_.FullName -match "\\src\\main\\" -and $_.Extension -match "\.(java|kt)$"
} | ForEach-Object {
  $content = [IO.File]::ReadAllText($_.FullName)
  $updated = $content.Replace("BUGTRACK", "BUGTRACK")
  $updated = $updated.Replace("toBugTrackTrace", "toBugTrackTrace")
  $updated = $updated.Replace("getBugTrackTraceHeader", "getBugTrackTraceHeader")
  $updated = $updated.Replace("Instrumenter.BUGTRACK", "Instrumenter.BUGTRACK")
  $updated = $updated.Replace("bugtrackingTraceHeader", "bugtrackTraceHeader")
  if ($updated -ne $content) {
    [IO.File]::WriteAllText($_.FullName, $updated)
  }
}
