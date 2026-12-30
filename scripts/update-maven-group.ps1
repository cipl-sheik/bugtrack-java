$ErrorActionPreference = "Stop"
$root = "D:\_MyProjects\non-billable\bugtrack-java"
$skip = @(".git", ".gradle", "build", ".kotlin")

function ShouldSkip([string]$path) {
  $rel = $path.Substring($root.Length)
  foreach ($p in $skip) {
    if ($rel -match "[\\/]$([regex]::Escape($p))([\\/]|$)") { return $true }
  }
  return $false
}

function Rewrite([string]$text) {
  $text = $text.Replace("maven:io.github.cipl-sheik:", "maven:io.github.cipl-sheik:")
  $text = $text.Replace("maven:io.github.cipl-sheik:", "maven:io.github.cipl-sheik:")
  $text = $text.Replace("io.github.cipl-sheik:", "io.github.cipl-sheik:")
  $text = $text.Replace("io.github.cipl-sheik:", "io.github.cipl-sheik:")
  $text = $text.Replace("<groupId>io.github.cipl-sheik</groupId>", "<groupId>io.github.cipl-sheik</groupId>")
  $text = $text.Replace("<groupId>io.github.cipl-sheik</groupId>", "<groupId>io.github.cipl-sheik</groupId>")
  $text = $text.Replace('group = "io.github.cipl-sheik"', 'group = "io.github.cipl-sheik"')
  $text = $text.Replace('val group = "io.github.cipl-sheik"', 'val group = "io.github.cipl-sheik"')
  $text = $text.Replace("io.github.cipl-sheik/", "io.github.cipl-sheik/")
  $text = $text.Replace("maven-central/v/io.github.cipl-sheik/", "maven-central/v/io.github.cipl-sheik/")
  $text = $text.Replace("central.sonatype.com/artifact/io.github.cipl-sheik/", "central.sonatype.com/artifact/io.github.cipl-sheik/")
  return $text
}

Get-ChildItem $root -Recurse -File -Force | Where-Object { -not (ShouldSkip $_.FullName) } | ForEach-Object {
  try {
    $content = [IO.File]::ReadAllText($_.FullName)
    if ($content -match "com\.ciplnew") {
      $updated = Rewrite $content
      if ($updated -ne $content) {
        [IO.File]::WriteAllText($_.FullName, $updated)
      }
    }
  } catch {
  }
}

Write-Host "MAVEN_GROUP_UPDATED"
