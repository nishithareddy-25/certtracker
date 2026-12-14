#!/bin/bash
# CertTracker Endpoint Agent - Linux/macOS Bash
# Collects CPU, Memory, Disk, IP, Hostname and sends telemetry to Railway backend

set -euo pipefail

SERVER_URL="${1:-}"
ENDPOINT_ID="${2:-$(hostname)}"
INTERVAL_SECONDS="${3:-60}"
API_KEY="${4:-}"

if [[ -z "$SERVER_URL" ]]; then
    echo "Usage: $0 <SERVER_URL> [ENDPOINT_ID] [INTERVAL_SECONDS] [API_KEY]"
    echo "Example: $0 https://certtracker-production.up.railway.app my-laptop 60"
    exit 1
fi

# Remove trailing slash from server URL
SERVER_URL="${SERVER_URL%/}"

get_system_metrics() {
    # CPU Usage (using mpstat or /proc/stat)
    if command -v mpstat >/dev/null 2>&1; then
        CPU_USAGE=$(mpstat 1 1 | awk '/Average:/ {print 100 - $NF}')
    else
        # Fallback using /proc/stat
        read -r cpu user nice system idle iowait irq softirq steal guest guest_nice < /proc/stat
        sleep 1
        read -r cpu2 user2 nice2 system2 idle2 iowait2 irq2 softirq2 steal2 guest2 guest_nice2 < /proc/stat
        TOTAL=$((user2+nice2+system2+idle2+iowait2+irq2+softirq2+steal2 - user-nice-system-idle-iowait-irq-softirq-steal))
        IDLE=$((idle2 - idle))
        CPU_USAGE=$(awk "BEGIN {printf \"%.2f\", (1 - $IDLE/$TOTAL) * 100}")
    fi

    # Memory Usage
    if [[ "$OSTYPE" == "darwin"* ]]; then
        # macOS
        MEM_TOTAL=$(sysctl -n hw.memsize)
        MEM_FREE=$(vm_stat | awk '/Pages free/ {print $3}' | sed 's/\.//')
        MEM_FREE=$((MEM_FREE * 4096))
        MEM_USAGE=$(awk "BEGIN {printf \"%.2f\", (1 - $MEM_FREE/$MEM_TOTAL) * 100}")
    else
        # Linux
        MEM_TOTAL=$(grep MemTotal /proc/meminfo | awk '{print $2}')
        MEM_AVAILABLE=$(grep MemAvailable /proc/meminfo | awk '{print $2}')
        MEM_USAGE=$(awk "BEGIN {printf \"%.2f\", (1 - $MEM_AVAILABLE/$MEM_TOTAL) * 100}")
    fi

    # Disk Usage (root partition)
    DISK_USAGE=$(df -h / | awk 'NR==2 {gsub(/%/, "", $5); print $5}')

    # Hostname
    HOSTNAME=$(hostname)

    # OS Info
    if [[ "$OSTYPE" == "darwin"* ]]; then
        OS_INFO="macOS $(sw_vers -productVersion)"
    else
        OS_INFO="Linux $(uname -r)"
    fi

    # Local IP Address (non-loopback)
    if [[ "$OSTYPE" == "darwin"* ]]; then
        IP_ADDRESS=$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null || echo "127.0.0.1")
    else
        IP_ADDRESS=$(hostname -I | awk '{print $1}')
        if [[ -z "$IP_ADDRESS" ]]; then
            IP_ADDRESS=$(ip route get 8.8.8.8 | awk '{print $7; exit}')
        fi
        if [[ -z "$IP_ADDRESS" ]]; then
            IP_ADDRESS="127.0.0.1"
        fi
    fi

    # Timestamp in milliseconds
    TIMESTAMP=$(date +%s%3N)

    # Output JSON
    cat <<EOF
{
    "endpointId": "$ENDPOINT_ID",
    "hostname": "$HOSTNAME",
    "ipAddress": "$IP_ADDRESS",
    "operatingSystem": "$OS_INFO",
    "cpuUsage": $CPU_USAGE,
    "memoryUsage": $MEM_USAGE,
    "diskUsage": $DISK_USAGE,
    "timestamp": $TIMESTAMP
}
EOF
}

send_telemetry() {
    local json="$1"
    local headers=(-H "Content-Type: application/json")
    
    if [[ -n "$API_KEY" ]]; then
        headers+=(-H "Authorization: Bearer $API_KEY")
    fi

    if curl -s -X POST "${SERVER_URL}/api/agent/heartbeat" \
        "${headers[@]}" \
        -d "$json" \
        --max-time 10 \
        -w "\n%{http_code}"; then
        return 0
    else
        return 1
    fi
}

echo "============================================"
echo "CertTracker Endpoint Agent - Linux/macOS"
echo "Server: $SERVER_URL"
echo "Endpoint ID: $ENDPOINT_ID"
echo "Interval: ${INTERVAL_SECONDS}s"
echo "============================================"

while true; do
    JSON=$(get_system_metrics)
    RESPONSE=$(send_telemetry "$JSON")
    HTTP_CODE=$(echo "$RESPONSE" | tail -n1)
    BODY=$(echo "$RESPONSE" | head -n-1)
    
    if [[ "$HTTP_CODE" == "200" ]]; then
        CPU=$(echo "$JSON" | grep -o '"cpuUsage":[0-9.]*' | cut -d: -f2)
        MEM=$(echo "$JSON" | grep -o '"memoryUsage":[0-9.]*' | cut -d: -f2)
        DISK=$(echo "$JSON" | grep -o '"diskUsage":[0-9.]*' | cut -d: -f2)
        echo "[$(date '+%Y-%m-%d %H:%M:%S')] Heartbeat sent - CPU: ${CPU}% RAM: ${MEM}% Disk: ${DISK}% - Status: $(echo "$BODY" | grep -o '"status":"[^"]*"' | cut -d: -f2 | tr -d '"')"
    else
        echo "[$(date '+%Y-%m-%d %H:%M:%S')] Failed to send telemetry (HTTP $HTTP_CODE): $BODY"
    fi
    
    sleep "$INTERVAL_SECONDS"
done