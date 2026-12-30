$ErrorActionPreference = "Stop"
$root = "D:\_MyProjects\non-billable\bugtrack-java"

$skipDirNames = @(".git", ".gradle", "build", ".kotlin", "node_modules")
$textExt = @(
  ".java", ".kt", ".kts", ".gradle", ".xml", ".md", ".txt", ".properties", ".yml", ".yaml",
  ".json", ".toml", ".imports", ".factories", ".pro", ". MF", ".MF", ".html", ".css", ".js",
  ".sh", ".bat", ".ps1", ".cfg", ".ini", ".csv", ".api", ".kotlin_module", ".MF"
)

function ShouldSkipDir([string]$path) {
  $parts = $path.Substring($root.Length).Split([IO.Path]::DirectorySeparatorChar)
  foreach ($p in $parts) {
    if ($skipDirNames -contains $p) { return $true }
  }
  return $false
}

function Rewrite([string]$text) {
  $text = $text.Replace("bugtracking-spring-boot", "bugtracking-spring-boot")
  $text = $text.Replace("bugtrackingSpringBoot", "bugtrackingSpringBoot")
  $text = $text.Replace("BugtrackingSpringBoot", "BugtrackingSpringBoot")
  $text = $text.Replace("com.ciplnew.bugtracking", "com.ciplnew.bugtracking")
  $text = $text.Replace("com/ciplnew/bugtracking", "com/ciplnew/bugtracking")
  $text = $text.Replace("com\ciplnew\bugtracking", "com\ciplnew\bugtracking")
  $text = $text.Replace("BugTrack", "BugTrack")
  $text = $text.Replace("BUGTRACK", "BUGTRACK")
  $text = $text.Replace("bugtracking", "bugtracking")
  return $text
}

Write-Host "Rewriting file contents..."
Get-ChildItem $root -Recurse -File -Force | Where-Object {
  -not (ShouldSkipDir $_.DirectoryName) -and $_.FullName -ne (Join-Path $root "LICENSE")
} | ForEach-Object {
  $ext = $_.Extension
  $name = $_.Name
  $isText = ($textExt -contains $ext) -or ($name -match "^(Makefile|gradlew|settings\.gradle|build\.gradle|README|CHANGELOG|CONTRIBUTING|AGENTS|CLAUDE)") -or ($ext -eq "")
  if (-not $isText) { return }
  try {
    $bytes = [IO.File]::ReadAllBytes($_.FullName)
    if ($bytes.Length -ge 2 -and $bytes[0] -eq 0xFF -and $bytes[1] -eq 0xFE) { return }
    $content = [IO.File]::ReadAllText($_.FullName)
    if ($content -notmatch "bugtracking|BugTrack|BUGTRACK") { return }
    $updated = Rewrite $content
    if ($updated -ne $content) {
      [IO.File]::WriteAllText($_.FullName, $updated)
    }
  } catch {
    Write-Host "SKIP_READ $($_.FullName) $($_.Exception.Message)"
  }
}

Write-Host "Renaming files..."
Get-ChildItem $root -Recurse -File -Force | Where-Object {
  -not (ShouldSkipDir $_.DirectoryName) -and $_.Name -match "bugtracking|BugTrack|BUGTRACK"
} | Sort-Object { $_.FullName.Length } -Descending | ForEach-Object {
  $newName = Rewrite $_.Name
  if ($newName -ne $_.Name) {
    $dest = Join-Path $_.DirectoryName $newName
    if (-not (Test-Path $dest)) {
      Rename-Item -LiteralPath $_.FullName -NewName $newName
    }
  }
}

Write-Host "Moving package directories..."
Get-ChildItem $root -Recurse -Directory -Force | Where-Object {
  -not (ShouldSkipDir $_.FullName) -and $_.FullName -match "[\\/]io[\\/]bugtracking$"
} | Sort-Object { $_.FullName.Length } -Descending | ForEach-Object {
  $src = $_.FullName
  $dest = $src -replace "[\\/]io[\\/]bugtracking$", "\com\ciplnew\bugtracking"
  New-Item -ItemType Directory -Force -Path $dest | Out-Null
  Get-ChildItem -LiteralPath $src -Force | ForEach-Object {
    $target = Join-Path $dest $_.Name
    if (Test-Path $target) {
      if ($_.PSIsContainer) {
        Copy-Item -LiteralPath $_.FullName -Destination $target -Recurse -Force
        Remove-Item -LiteralPath $_.FullName -Recurse -Force
      }
    } else {
      Move-Item -LiteralPath $_.FullName -Destination $target
    }
  }
  $ioDir = Split-Path $src -Parent
  if ((Test-Path $src) -and -not (Get-ChildItem -LiteralPath $src -Force | Select-Object -First 1)) {
    Remove-Item -LiteralPath $src -Force
  }
  if ((Test-Path $ioDir) -and -not (Get-ChildItem -LiteralPath $ioDir -Force | Select-Object -First 1)) {
    Remove-Item -LiteralPath $ioDir -Force
  }
}

Write-Host "Renaming directories..."
Get-ChildItem $root -Recurse -Directory -Force | Where-Object {
  -not (ShouldSkipDir $_.FullName) -and $_.Name -match "bugtracking|BugTrack|BUGTRACK"
} | Sort-Object { $_.FullName.Length } -Descending | ForEach-Object {
  $newName = Rewrite $_.Name
  if ($newName -ne $_.Name) {
    $dest = Join-Path $_.Parent.FullName $newName
    if (-not (Test-Path $dest)) {
      Rename-Item -LiteralPath $_.FullName -NewName $newName
    } else {
      Write-Host "DIR_EXISTS $dest"
    }
  }
}

Write-Host "RENAME_DONE"
