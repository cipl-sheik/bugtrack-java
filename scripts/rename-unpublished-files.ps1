$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Get-ChildItem $root -Recurse -File | Where-Object {
  $_.FullName -match "\\src\\main\\" -and $_.Name -match "BugTrack"
} | Sort-Object FullName -Descending | ForEach-Object {
  $newName = $_.Name.Replace("BugTrack", "BugTrack")
  $dest = Join-Path $_.DirectoryName $newName
  if (-not (Test-Path $dest)) {
    Rename-Item $_.FullName $newName
  }
}
