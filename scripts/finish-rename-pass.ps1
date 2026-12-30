$ErrorActionPreference = "Stop"
$root = "D:\_MyProjects\non-billable\bugtrack-java"
$skipDirNames = @(".git", ".gradle", "build", ".kotlin")

function ShouldSkip([string]$path) {
  $rel = $path.Substring($root.Length)
  foreach ($p in $skipDirNames) {
    if ($rel -match "[\\/]$([regex]::Escape($p))([\\/]|$)") { return $true }
  }
  return $false
}

function Rewrite([string]$text) {
  $text = $text.Replace("com.ciplnew.bugtracking", "com.ciplnew.bugtracking")
  $text = $text.Replace("com/ciplnew/bugtracking", "com/ciplnew/bugtracking")
  $text = $text.Replace("com\ciplnew\bugtracking", "com\ciplnew\bugtracking")
  $text = $text.Replace("BugTrack", "BugTrack")
  $text = $text.Replace("BUGTRACK", "BUGTRACK")
  $text = $text.Replace("bugtracking", "bugtracking")
  return $text
}

Get-ChildItem $root -Recurse -File -Force | Where-Object {
  -not (ShouldSkip $_.FullName) -and $_.FullName -ne (Join-Path $root "LICENSE")
} | ForEach-Object {
  try {
    $content = [IO.File]::ReadAllText($_.FullName)
    if ($content -match "bugtracking|BugTrack|BUGTRACK") {
      $updated = Rewrite $content
      if ($updated -ne $content) {
        [IO.File]::WriteAllText($_.FullName, $updated)
      }
    }
  } catch {
  }
}

Get-ChildItem $root -Recurse -Force | Where-Object {
  -not (ShouldSkip $_.FullName) -and $_.Name -match "bugtracking|BugTrack|BUGTRACK"
} | Sort-Object { $_.FullName.Length } -Descending | ForEach-Object {
  $newName = Rewrite $_.Name
  if ($newName -ne $_.Name) {
    $parent = if ($_.PSIsContainer) { $_.Parent.FullName } else { $_.DirectoryName }
    $dest = Join-Path $parent $newName
    if (-not (Test-Path $dest)) {
      Rename-Item -LiteralPath $_.FullName -NewName $newName
    }
  }
}

Write-Host "SECOND_PASS_DONE"
