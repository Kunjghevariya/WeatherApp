[CmdletBinding(SupportsShouldProcess)]
param()
$root = Split-Path -Parent $PSScriptRoot
$output = Join-Path $root 'release-output'
if (!(Test-Path -LiteralPath $output -PathType Container)) { return }
if ((Get-Item -LiteralPath $output).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Refusing linked output folder' }
$names = @(
    'WeatherFlow-Release-TestAds.apk',
    'WeatherFlow-Ads-V3-Release.apk',
    'WeatherFlow-CrossDevice-Ads-V5.apk',
    'WeatherFlow-Ads-Diagnostics-V6.apk',
    'WeatherFlow-V7-Standard.apk',
    'WeatherFlow-V7-Independent.apk',
    'WeatherFlow-v1.0.5-Internal-TestAds.aab',
    'WeatherFlow-V9-Optimized.apk'
)
foreach ($name in $names) {
    $path = Join-Path $output $name
    if (Test-Path -LiteralPath $path -PathType Leaf) {
        if ((Get-Item -LiteralPath $path).Attributes -band [IO.FileAttributes]::ReparsePoint) { continue }
        if ($PSCmdlet.ShouldProcess($path, 'Remove old WeatherFlow test artifact')) {
            Remove-Item -LiteralPath $path -ErrorAction Stop
            Write-Output "Removed $path"
        }
    }
}
