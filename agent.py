#!/usr/bin/env python3
"""
CertTracker Endpoint Agent - Python (cross-platform: Linux, macOS, Windows)
Collects CPU, Memory, Disk, IP, Hostname and sends telemetry to Railway backend

Requirements: pip install psutil requests
"""

import json
import time
import socket
import platform
import sys
import argparse
from datetime import datetime

try:
    import psutil
    import requests
except ImportError:
    print("Missing dependencies. Install with: pip install psutil requests")
    sys.exit(1)


def get_system_metrics(endpoint_id: str) -> dict:
    """Collect system metrics using psutil."""
    
    # CPU Usage (interval=1 for accurate reading)
    cpu_usage = round(psutil.cpu_percent(interval=1), 2)
    
    # Memory Usage
    mem = psutil.virtual_memory()
    memory_usage = round(mem.percent, 2)
    
    # Disk Usage (root partition)
    disk = psutil.disk_usage('/')
    disk_usage = round((disk.used / disk.total) * 100, 2)
    
    # Hostname
    hostname = socket.gethostname()
    
    # OS Info
    os_info = f"{platform.system()} {platform.release()}"
    
    # Local IP Address (non-loopback)
    ip_address = "127.0.0.1"
    try:
        # Get all network interfaces
        for interface, addrs in psutil.net_if_addrs().items():
            for addr in addrs:
                if addr.family == socket.AF_INET and not addr.address.startswith("127."):
                    ip_address = addr.address
                    break
            if ip_address != "127.0.0.1":
                break
    except Exception:
        pass
    
    # Timestamp in milliseconds
    timestamp = int(time.time() * 1000)
    
    return {
        "endpointId": endpoint_id,
        "hostname": hostname,
        "ipAddress": ip_address,
        "operatingSystem": os_info,
        "cpuUsage": cpu_usage,
        "memoryUsage": memory_usage,
        "diskUsage": disk_usage,
        "timestamp": timestamp
    }


def send_telemetry(server_url: str, payload: dict, api_key: str = "") -> tuple:
    """Send telemetry to the server."""
    url = f"{server_url.rstrip('/')}/api/agent/heartbeat"
    
    headers = {
        "Content-Type": "application/json"
    }
    if api_key:
        headers["Authorization"] = f"Bearer {api_key}"
    
    try:
        response = requests.post(url, json=payload, headers=headers, timeout=10)
        return response.status_code, response.json() if response.content else {}
    except requests.exceptions.RequestException as e:
        return 0, {"error": str(e)}


def main():
    parser = argparse.ArgumentParser(description="CertTracker Endpoint Agent")
    parser.add_argument("server_url", help="Base URL of CertTracker Railway deployment")
    parser.add_argument("--endpoint-id", default=socket.gethostname(), help="Unique endpoint identifier")
    parser.add_argument("--interval", type=int, default=60, help="Heartbeat interval in seconds")
    parser.add_argument("--api-key", default="", help="Optional API key for authentication")
    
    args = parser.parse_args()
    
    print("============================================")
    print("CertTracker Endpoint Agent - Python")
    print(f"Server: {args.server_url}")
    print(f"Endpoint ID: {args.endpoint_id}")
    print(f"Interval: {args.interval}s")
    print("============================================")
    
    try:
        while True:
            metrics = get_system_metrics(args.endpoint_id)
            status_code, response = send_telemetry(args.server_url, metrics, args.api_key)
            
            timestamp = datetime.now().strftime('%Y-%m-%d %H:%M:%S')
            if status_code == 200:
                status = response.get('status', 'unknown')
                print(f"[{timestamp}] Heartbeat sent - CPU: {metrics['cpuUsage']}% RAM: {metrics['memoryUsage']}% Disk: {metrics['diskUsage']}% - Status: {status}")
            else:
                error = response.get('error', 'Unknown error') if isinstance(response, dict) else str(response)
                print(f"[{timestamp}] Failed to send telemetry (HTTP {status_code}): {error}")
            
            time.sleep(args.interval)
            
    except KeyboardInterrupt:
        print("\nAgent stopped by user")
    except Exception as e:
        print(f"Agent error: {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()