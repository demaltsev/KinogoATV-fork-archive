param(
    [string]$ProjectRoot = (Split-Path -Parent $PSScriptRoot)
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function New-Canvas {
    param([int]$Width, [int]$Height)
    return [System.Drawing.Bitmap]::new(
        $Width,
        $Height,
        [System.Drawing.Imaging.PixelFormat]::Format32bppArgb
    )
}

function Save-ResizedMark {
    param(
        [System.Drawing.Image]$Mark,
        [int]$Width,
        [int]$Height,
        [bool]$BlackBackground,
        [double]$Scale = 1.0,
        [string]$OutputPath
    )

    $bitmap = New-Canvas -Width $Width -Height $Height
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    try {
        $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
        $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
        $graphics.Clear(
            $(if ($BlackBackground) {
                [System.Drawing.Color]::Black
            } else {
                [System.Drawing.Color]::Transparent
            })
        )
        $markSize = [Math]::Floor([Math]::Min($Width, $Height) * $Scale)
        $bounds = [System.Drawing.RectangleF]::new(
            ($Width - $markSize) / 2.0,
            ($Height - $markSize) / 2.0,
            $markSize,
            $markSize
        )
        $graphics.DrawImage($Mark, $bounds)
        $directory = Split-Path -Parent $OutputPath
        [System.IO.Directory]::CreateDirectory($directory) | Out-Null
        $bitmap.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)
    }
    finally {
        $graphics.Dispose()
        $bitmap.Dispose()
    }
}

$resourceRoot = Join-Path $ProjectRoot 'app\src\main\res'
$markPath = Join-Path $resourceRoot 'drawable-nodpi\ic_cinema_mark.png'
if (-not (Test-Path -LiteralPath $markPath)) {
    throw "Cinema mark is missing: $markPath"
}

$mark = [System.Drawing.Image]::FromFile($markPath)
try {
    $bannerSizes = [ordered]@{
        mdpi = @(160, 90); hdpi = @(240, 135); xhdpi = @(320, 180)
        xxhdpi = @(480, 270); xxxhdpi = @(640, 360)
    }
    foreach ($density in $bannerSizes.Keys) {
        $size = $bannerSizes[$density]
        Save-ResizedMark -Mark $mark -Width $size[0] -Height $size[1] `
            -BlackBackground $true -Scale 0.8 `
            -OutputPath (Join-Path $resourceRoot "mipmap-$density\tv_banner.png")
    }

    $launcherSizes = [ordered]@{
        mdpi = 48; hdpi = 72; xhdpi = 96; xxhdpi = 144; xxxhdpi = 192
    }
    foreach ($density in $launcherSizes.Keys) {
        $size = $launcherSizes[$density]
        Save-ResizedMark -Mark $mark -Width $size -Height $size `
            -BlackBackground $false -Scale 1.0 `
            -OutputPath (Join-Path $resourceRoot "mipmap-$density\ic_launcher.png")
    }

    $foregroundSizes = [ordered]@{
        mdpi = 108; hdpi = 162; xhdpi = 216; xxhdpi = 324; xxxhdpi = 432
    }
    foreach ($density in $foregroundSizes.Keys) {
        $size = $foregroundSizes[$density]
        Save-ResizedMark -Mark $mark -Width $size -Height $size `
            -BlackBackground $false -Scale 1.0 `
            -OutputPath (Join-Path $resourceRoot "drawable-$density\ic_launcher_foreground_atv.png")
    }
}
finally {
    $mark.Dispose()
}

Write-Host "Generated app-mark Android TV banner and launcher icons under $resourceRoot"
