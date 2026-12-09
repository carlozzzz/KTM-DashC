param(
    [Parameter(Mandatory = $true)][string]$KeyDirectory,
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Platform = 'android-35',
    [string]$BuildTools = '35.0.0'
)
$ErrorActionPreference = 'Stop'
if (!$Sdk) { $Sdk = $env:ANDROID_SDK_ROOT }
if (!$Sdk) { $Sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$key = Join-Path $KeyDirectory 'dashos-stock.p12'
$password = Join-Path $KeyDirectory 'dashos-stock.dpapi'
if (!(Test-Path -LiteralPath $key -PathType Leaf) -or !(Test-Path -LiteralPath $password -PathType Leaf)) {
    throw 'Existing Global release key/password pair is required.'
}
$secure = ConvertTo-SecureString ([IO.File]::ReadAllText($password))
try {
    $env:DASHOS_STOCK_SIGN_PASS = [System.Management.Automation.PSCredential]::new('stock', $secure).GetNetworkCredential().Password
    & py -3 (Join-Path $PSScriptRoot 'build.py') --global --sdk $Sdk --platform $Platform --build-tools $BuildTools --key-store $key
    if ($LASTEXITCODE -ne 0) { throw "Global build failed ($LASTEXITCODE)." }
} finally {
    Remove-Item Env:\DASHOS_STOCK_SIGN_PASS -ErrorAction SilentlyContinue
    $secure.Dispose()
}
