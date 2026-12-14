<# 
.SYNOPSIS
    CertTracker Endpoint Agent - Windows PowerShell
    Collects CPU, Memory, Disk, IP, Hostname and sends telemetry to Railway backend

.DESCRIPTION
    This script runs continuously and sends heartbeat telemetry every 60 seconds
    to the CertTracker Railway deployment at /api/agent/heartbeat

.PARAMETER ServerUrl
    Base URL of the CertTracker Railway deployment (e.g., https://certtracker-production.up.railway.app)
.PARAMETER EndpointId
    Unique identifier for this endpoint (defaults to hostname)
.PARAMETER IntervalSeconds
    Heartbeat interval in seconds (default: 60)
.PARAMETER ApiKey
    Optional API key for authentication

.EXAMPLE
    .\agent.ps1 -ServerUrl "https://certtracker-production.up.railway.app"
.EXAMPLE
    .\agent.ps1 -ServerUrl "https://certtracker-production.up.railway.app" -IntervalSeconds 30 -ApiKey "your-api-key"
#>

param(
    [Parameter(Mandatory=$true)]
    [string]$ServerUrl,

    [string]$EndpointId = $env:COMPUTERNAME,

    [int]$IntervalSeconds = 60,

    [string]$ApiKey = ""
)

# Ensure TLS 1.2
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

function Get-SystemMetrics {
    $metrics = @{}

    # CPU Usage (using WMI for accuracy)
    try {
        $cpu = Get-CimInstance Win32_Processor | Measure-Object -Property LoadPercentage -Average
        $metrics.cpuUsage = [math]::Round($cpu.Average, 2)
    } catch {
        $metrics.cpuUsage = 0.0
    }

    # Memory Usage
    try {
        $mem = Get-CimInstance Win32_OperatingSystem
        $total = $mem.TotalVisibleMemorySize
        $free = $mem.FreePhysicalMemory
        $used = $total - $free
        $metrics.memoryUsage = [math]::Round(($used / $total) * 100, 2)
    } catch {
        $metrics.memoryUsage = 0.0
    }

    # Disk Usage (C: drive)
    try {
        $disk = Get-CimInstance Win32_LogicalDisk -Filter "DeviceID='C:'"
        $total = $disk.Size
        $free = $disk.FreeSpace
        $used = $total - $free
        $metrics.diskUsage = [math]::Round(($used / $total) * 100, 2)
    } catch {
        $metrics.diskUsage = 0.0
    }

    # Hostname
    $metrics.hostname = $env:COMPUTERNAME

    # OS Info
    try {
        $os = Get-CimInstance Win32_OperatingSystem
        $metrics.operatingSystem = "$($os.Caption) $($os.Version)"
    } catch {
        $metrics.operatingSystem = "Windows"
    }

    # Local IP Address (non-loopback)
    try {
        $ip = (Get-NetIPAddress -AddressFamily IPv4 -InterfaceAlias * | 
               Where-Object { $_.IPAddress -notlike "127.*" -and $_.PrefixOrigin -ne "WellKnown" } | 
               Select-Object -First 1).IPAddress
        if (-not $ip) {
            $ip = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike "127.*" } | Select-Object -First 1).IPAddress
        }
        $metrics.ipAddress = $ip
    } catch {
        $metrics.ipAddress = "127.0.0.1"
    }

    return $metrics
}

function Send-Telemetry {
    param($metrics)

    $payload = @{
        endpointId = $EndpointId
        hostname   = $metrics.hostname
        ipAddress  = $metrics.ipAddress
        operatingSystem = $metrics.operatingSystem
        cpuUsage   = $metrics.cpuUsage
        memoryUsage = $metrics.memoryUsage
        diskUsage  = $metrics.diskUsage
        timestamp  = [long]([DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds())
    }

    $json = $payload | ConvertTo-Json -Depth 5 -Compress

    $headers = @{
        "Content-Type" = "application/json"
    }
    if ($ApiKey) {
        $headers["Authorization"] = "Bearer $ApiKey"
    }

    try {
        $response = Invoke-RestMethod -Method Post -Uri "$ServerUrl/api/agent/heartbeat" -Body $json -Headers $headers -TimeoutSec 10
        Write-Host "[$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')] Heartbeat sent - CPU: $($metrics.cpuUsage)% RAM: $($metrics.memoryUsage)% Disk: $($metrics.diskUsage)% - Status: $($response.status)"
        return $true
    } catch {
        Write-Error "[$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')] Failed to send telemetry: $($_.Exception.Message)"
        return $false
    }
}

# Main loop
Write-Host "============================================"
Write-Host "CertTracker Endpoint Agent - Windows"
Write-Host "Server: $ServerUrl"
Write-Host "Endpoint ID: $EndpointId"
Write-Host "Interval: ${IntervalSeconds}s"
Write-Host "============================================"

while ($true) {
    $metrics = Get-SystemMetrics
    Send-Telemetry -metrics $metrics
    Start-Sleep -Seconds $IntervalSeconds
}