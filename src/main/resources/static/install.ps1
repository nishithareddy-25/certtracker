# Smart Zero-Duplicate Endpoint Agent (Upgrades Auto-Discovered Row Automatically)
$serverIp = "192.168.0.102:8080"
$baseUrl = "http://$serverIp/api/endpoints"
$agentPath = "$env:USERPROFILE\agent.ps1"

@'
$baseUrl = "http://192.168.0.102:8080/api/endpoints"

function Get-NetDetails {
    $netAdapter = Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -ne $null -and $_.NetAdapter.Status -eq "Up" } | Select-Object -First 1
    return @{
        ip      = $netAdapter.IPv4Address.IPAddress
        mac     = $netAdapter.NetAdapter.MacAddress
        network = $netAdapter.NetProfile.Name
    }
}

$net = Get-NetDetails
$osInfo = Get-CimInstance Win32_OperatingSystem
$myHost = $env:COMPUTERNAME
$myIp = $net.ip

# 1. Fetch existing list & check if NetworkDiscoveryService already added this device
$list = Invoke-RestMethod -Uri $baseUrl -Method Get
$target = $list | Where-Object {
    ($_.hostname -and $_.hostname.ToLower().StartsWith($myHost.ToLower())) -or
    ($_.deviceName -and $_.deviceName.ToLower().StartsWith($myHost.ToLower())) -or
    ($_.ipAddress -and $_.ipAddress.StartsWith($myIp))
} | Select-Object -First 1

if (-not $target) {
    # Device not in DB yet -> Create new entry
    $newDevice = @{
        employeeId      = [long](Get-Random -Minimum 1000 -Maximum 9999)
        employeeName    = $env:USERNAME
        deviceName      = $myHost
        hostname        = $myHost
        ipAddress       = "$myIp [$($net.mac)]"
        operatingSystem = "$($osInfo.Caption) | Net: $($net.network)"
        status          = "ONLINE"
        cpuUsage        = 0.0
        memoryUsage     = 0.0
        diskUsage       = 0.0
    } | ConvertTo-Json
    $target = Invoke-RestMethod -Uri $baseUrl -Method Post -ContentType "application/json" -Body $newDevice
} else {
    # Auto-discovered row found! Upgrade the SAME row without creating a duplicate
    $target.employeeName    = $env:USERNAME
    $target.deviceName      = $myHost
    $target.hostname        = $myHost
    $target.ipAddress       = "$myIp [$($net.mac)]"
    $target.operatingSystem = "$($osInfo.Caption) | Net: $($net.network)"
    $target.status          = "ONLINE"

    $upgradeBody = $target | ConvertTo-Json -Depth 5
    $target = Invoke-RestMethod -Uri "$baseUrl/$($target.id)" -Method Put -ContentType "application/json" -Body $upgradeBody
}

# 2. Continuous live telemetry loop updating the exact same row ID
while($true) {
    try {
        $cpu = [math]::Round((Get-Counter '\Processor(_Total)\% Processor Time').CounterSamples.CookedValue, 1)
        $os = Get-CimInstance Win32_OperatingSystem
        $ram = [math]::Round((($os.TotalVisibleMemorySize - $os.FreePhysicalMemory) / $os.TotalVisibleMemorySize) * 100, 1)
        $diskObj = Get-CimInstance Win32_LogicalDisk -Filter "DeviceID='C:'"
        $disk = [math]::Round((($diskObj.Size - $diskObj.FreeSpace) / $diskObj.Size) * 100, 1)
        $net = Get-NetDetails

        $target.deviceName      = $myHost
        $target.hostname        = $myHost
        $target.employeeName    = $env:USERNAME
        $target.ipAddress       = "$($net.ip) [$($net.mac)]"
        $target.operatingSystem = "$($osInfo.Caption) | Net: $($net.network)"
        $target.cpuUsage        = $cpu
        $target.memoryUsage     = $ram
        $target.diskUsage       = $disk
        $target.status          = "ONLINE"

        $body = $target | ConvertTo-Json -Depth 5
        Invoke-RestMethod -Uri "$baseUrl/$($target.id)" -Method Put -ContentType "application/json" -Body $body | Out-Null
    } catch {}
    Start-Sleep 10
}
'@ | Set-Content -Path $agentPath -Force

# Stop older background PowerShell agents and launch updated agent
Get-Process powershell -ErrorAction SilentlyContinue | Where-Object { $_.Id -ne $PID } | Stop-Process -Force

$action = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-WindowStyle Hidden -ExecutionPolicy Bypass -File `"$agentPath`""
$trigger = New-ScheduledTaskTrigger -AtLogOn
Register-ScheduledTask -TaskName "CentralEndpointAgent" -Action $action -Trigger $trigger -Force | Out-Null

Start-Process powershell -ArgumentList "-WindowStyle Hidden -ExecutionPolicy Bypass -File `"$agentPath`""
Write-Host "Auto-discovered row upgraded & live metrics syncing!" -ForegroundColor Green