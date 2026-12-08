# CertTracker — Unified Monitoring System

CertTracker is a web-based monitoring and management application built with **Spring Boot**, **Java 21**, and **MySQL**. It brings together Dashboard overview, Website & SSL monitoring, Network / IP monitoring, Server monitoring, Laptop & Endpoint MDM management, Alerts, Reports, and Resource registration.

## Tech Stack

- **Backend:** Java 21, Spring Boot 3.5.6, Spring Data JPA
- **Database:** MySQL 8.0 (`unified_monitoring`)
- **Frontend:** HTML5, CSS3, JavaScript, Chart.js
- **Build Tool:** Maven (via Maven Wrapper `./mvnw` or `.\mvnw.cmd`)

## Modules & Navigation Flow

1. **Landing & Login:** `index.html` → `login.html`
2. **Workspace Modules:**
   - Dashboard (`dashboard.html`)
   - Website & SSL Monitoring (`expiry-monitoring.html`)
   - Network / IP Monitoring (`ip.html`)
   - Server Monitoring (`server-monitoring.html`)
   - Laptop & Endpoint MDM (`endpoint.html`)
3. **Management Modules:**
   - Alerts (`alerts.html`)
   - Reports (`reports.html`)
   - Add & Verify Resource (`add-resource.html`)
   - Settings (`settings.html`)

## Prerequisites

1. **Java 21** installed and available in `PATH`
2. **MySQL 8.0** running locally on port `3306` with database `unified_monitoring` created:
   ```sql
   CREATE DATABASE IF NOT EXISTS unified_monitoring;