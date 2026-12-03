# Generates the branded left-hand images used by the Inno Setup wizard.
# Inno picks wizard-light.png in light mode and wizard.png in dark mode.
# Run after the app icon changes: npm run installer:assets
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent $PSScriptRoot
$iconPath = Join-Path $root 'src-tauri\icons\icon.png'
$outDir = Join-Path $root 'installer\assets'
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function New-WizardPanel {
  param(
    [Parameter(Mandatory=$true)][bool]$Dark,
    [Parameter(Mandatory=$true)][string]$OutPath
  )

  $w = 328
  $h = 628
  $bmp = New-Object System.Drawing.Bitmap($w, $h)
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
  $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
  $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
  $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

  if ($Dark) {
    $bgTop = [System.Drawing.Color]::FromArgb(255, 32, 31, 36)
    $bgBottom = [System.Drawing.Color]::FromArgb(255, 17, 16, 20)
    $titleColor = [System.Drawing.Color]::FromArgb(255, 244, 243, 245)
    $subColor = [System.Drawing.Color]::FromArgb(255, 150, 150, 157)
    $glowAlpha = 46
  } else {
    $bgTop = [System.Drawing.Color]::FromArgb(255, 250, 248, 253)
    $bgBottom = [System.Drawing.Color]::FromArgb(255, 240, 236, 244)
    $titleColor = [System.Drawing.Color]::FromArgb(255, 28, 27, 31)
    $subColor = [System.Drawing.Color]::FromArgb(255, 92, 91, 97)
    $glowAlpha = 34
  }

  $rect = New-Object System.Drawing.Rectangle(0, 0, $w, $h)
  $bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush($rect, $bgTop, $bgBottom, 90)
  $g.FillRectangle($bg, $rect)

  # Soft green glow behind the mark.
  $glowPath = New-Object System.Drawing.Drawing2D.GraphicsPath
  $glowPath.AddEllipse(44, 54, 240, 240)
  $glow = New-Object System.Drawing.Drawing2D.PathGradientBrush($glowPath)
  $glow.CenterColor = [System.Drawing.Color]::FromArgb($glowAlpha, 92, 182, 123)
  $glow.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 92, 182, 123))
  $g.FillPath($glow, $glowPath)

  # App icon (512 px source, drawn at 128 px).
  $icon = [System.Drawing.Image]::FromFile($iconPath)
  $g.DrawImage($icon, (New-Object System.Drawing.Rectangle(100, 96, 128, 128)))
  $icon.Dispose()

  $title = New-Object System.Drawing.SolidBrush($titleColor)
  $sub = New-Object System.Drawing.SolidBrush($subColor)
  $green = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 92, 182, 123))
  $brandFont = New-Object System.Drawing.Font(
    'Segoe UI Semibold', 30,
    [System.Drawing.FontStyle]::Regular,
    [System.Drawing.GraphicsUnit]::Pixel
  )
  $subFont = New-Object System.Drawing.Font(
    'Microsoft YaHei UI', 16,
    [System.Drawing.FontStyle]::Regular,
    [System.Drawing.GraphicsUnit]::Pixel
  )
  $miniFont = New-Object System.Drawing.Font(
    'Segoe UI', 10,
    [System.Drawing.FontStyle]::Regular,
    [System.Drawing.GraphicsUnit]::Pixel
  )
  $center = New-Object System.Drawing.StringFormat
  $center.Alignment = [System.Drawing.StringAlignment]::Center

  $g.DrawString('Nexus', $brandFont, $title,
    (New-Object System.Drawing.RectangleF(0, 260, $w, 48)), $center)
  $g.DrawString('局域网音频传输', $subFont, $sub,
    (New-Object System.Drawing.RectangleF(0, 312, $w, 28)), $center)

  # Connection motif echoing the app's link glyph.
  $pen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(255, 92, 182, 123), 2)
  $g.DrawLine($pen, 134, 392, 194, 392)
  $g.FillEllipse($green, 126, 388, 8, 8)
  $g.FillEllipse($green, 194, 388, 8, 8)

  $g.DrawString('PC  →  NEXUS', $miniFont, $sub,
    (New-Object System.Drawing.RectangleF(0, 520, $w, 20)), $center)

  $bmp.Save($OutPath, [System.Drawing.Imaging.ImageFormat]::Png)

  $pen.Dispose()
  $green.Dispose()
  $sub.Dispose()
  $title.Dispose()
  $miniFont.Dispose()
  $subFont.Dispose()
  $brandFont.Dispose()
  $center.Dispose()
  $glow.Dispose()
  $glowPath.Dispose()
  $bg.Dispose()
  $g.Dispose()
  $bmp.Dispose()

  Write-Output "[Nexus] $OutPath"
}

New-WizardPanel -Dark $true  -OutPath (Join-Path $outDir 'wizard.png')
New-WizardPanel -Dark $false -OutPath (Join-Path $outDir 'wizard-light.png')
