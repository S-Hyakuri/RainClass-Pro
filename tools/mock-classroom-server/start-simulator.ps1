param(
    [int]$Port = 8787
)

$ErrorActionPreference = "Continue"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "=== RainClass Pro 0.3.0 本地仿真教室启动器 ===" -ForegroundColor Cyan

# Try configuring adb reverse automatically if a physical Android device is attached via USB
$adbCmd = Get-Command adb -ErrorAction SilentlyContinue
if ($null -ne $adbCmd) {
    $devices = & adb devices 2>$null | Select-String "\tdevice$"
    if ($devices) {
        Write-Host "[ADB] 检测到已连接真机，正在映射端口 adb reverse tcp:$Port tcp:$Port ..." -ForegroundColor Green
        & adb reverse "tcp:$Port" "tcp:$Port"
    } else {
        Write-Host "[ADB] 暂未检测到 USB 真机；如使用同局域网 Wi-Fi，请在手机端填写下方局域网 IP。" -ForegroundColor Yellow
    }
}

$lanIps = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" } |
    Select-Object -ExpandProperty IPAddress
if ($lanIps) {
    Write-Host "[LAN] 本机局域网候选地址: $($lanIps -join ', ') (端口 $Port)" -ForegroundColor DarkCyan
}

Write-Host "[WEB] 模拟老师控制台: http://127.0.0.1:$Port/teacher" -ForegroundColor Green
$env:PORT = "$Port"
& node (Join-Path $scriptDir "server.mjs")
