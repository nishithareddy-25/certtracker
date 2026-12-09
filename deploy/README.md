# CertTracker Deployment Runbook — Oracle Cloud Always Free / Linux VM

This guide covers deploying CertTracker on an Oracle Cloud Always Free Linux VM
(Ubuntu 22.04 LTS recommended). The same steps apply to other small free-tier
VMs (e.g., Google Cloud e2-micro) where memory is constrained.

## 1. Provision the VM

- **Oracle Cloud Always Free:** Check home-region availability for AMD shapes
  (VM.Standard.A1.Flex or VM.Standard.E2.1.Micro). Create the VM in your
  tenancy's home region; Always Free resources are region-specific.
- **Shape:** Choose a shape with at least 1 GB RAM. 512 MB is possible with
  swap but not recommended for reliable scheduled-task execution.
- **Boot volume:** 50+ GB (Always Free includes up to 200 GB total block
  storage).

## 2. Open Firewall / Security List Ports

In the Oracle Cloud Console (Networking → Virtual Cloud Network → Security
Lists), add ingress rules for the subnet:

| Protocol | Source | Port Range | Purpose |
|----------|--------|------------|---------|
| TCP | 0.0.0.0/0 | 22 | SSH (restrict to your IP in production) |
| TCP | 0.0.0.0/0 | 80 | HTTP (redirects to HTTPS) |
| TCP | 0.0.0.0/0 | 443 | HTTPS |

Also ensure the VM's OS firewall (if enabled, e.g., `ufw` or `firewalld`)
allows these ports.

## 3. Connect and Prepare the VM

```bash
ssh -i your-private-key.pem ubuntu@<vm-public-ip>

# Install Java 21 (Temurin) and nginx
sudo apt-get update
sudo apt-get install -y openjdk-21-jre-headless nginx certbot python3-certbot-nginx

# Create a dedicated service user
sudo useradd -r -m -s /bin/bash certtracker
sudo mkdir -p /opt/certtracker
sudo chown certtracker:certtracker /opt/certtracker
```

## 4. Add Swap (Constrained RAM VMs)

Free-tier VMs often have 1 GB or less RAM. Spring Boot with `@Scheduled`
background jobs benefits from swap to avoid OOM kills.

```bash
# 2 GB swap file
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```

## 5. Deploy the Application JAR

Build locally (Windows PowerShell, from `certtracker/`):

```powershell
.\mvnw.cmd clean package -DskipTests
```

Transfer the JAR to the VM:

```bash
scp -i your-private-key.pem target/certtracker-0.0.1-SNAPSHOT.jar \
  ubuntu@<vm-public-ip>:/tmp/

ssh -i your-private-key.pem ubuntu@<vm-public-ip>
sudo mv /tmp/certtracker-0.0.1-SNAPSHOT.jar /opt/certtracker/
sudo chown certtracker:certtracker /opt/certtracker/certtracker-0.0.1-SNAPSHOT.jar
```

## 6. Configure Environment Variables

Copy the template and fill in real values (never commit secrets):

```bash
sudo cp deploy/env.example /opt/certtracker/.env
sudo nano /opt/certtracker/.env   # replace all <placeholders>
sudo chown certtracker:certtracker /opt/certtracker/.env
sudo chmod 600 /opt/certtracker/.env
```

Required variables:
- `DB_URL` — managed MySQL JDBC URL (Oracle Cloud MySQL HeatWave, RDS, etc.)
- `DB_USERNAME` / `DB_PASSWORD` — dedicated app DB user
- `MAIL_USERNAME` / `MAIL_PASSWORD` — Gmail address + 16-char App Password
- `CORS_ALLOWED_ORIGINS` — comma-separated, e.g.
  `https://certtracker.example.com,https://www.certtracker.example.com`

Optional: `SMS_API_URL`, `SMS_API_KEY`, `SMS_FROM`.

## 7. Install systemd Service

```bash
sudo cp deploy/certtracker.service /etc/systemd/system/certtracker.service
sudo systemctl daemon-reload
sudo systemctl enable certtracker
sudo systemctl start certtracker
sudo systemctl status certtracker
```

Check logs:
```bash
journalctl -u certtracker -f
```

Look for: `Certificate Monitoring Backend is Running`

## 8. Configure Reverse Proxy (nginx + SSL)

```bash
sudo cp deploy/nginx-certtracker.conf.example /etc/nginx/sites-available/certtracker
sudo ln -sf /etc/nginx/sites-available/certtracker /etc/nginx/sites-enabled/
sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t
sudo systemctl enable nginx
sudo systemctl reload nginx
```

Obtain a Let's Encrypt certificate:

```bash
sudo certbot --nginx -d your-production-domain.com \
  -d www.certtracker.example.com \
  --email your-email@example.com \
  --agree-tos --no-eff-email
```

Test auto-renewal:
```bash
sudo certbot renew --dry-run
```

## 9. Verify Public HTTPS Endpoint

```bash
curl -I https://your-production-domain.com/          # 200 OK (landing page)
curl -I https://your-production-domain.com/robots.txt # 200 OK
curl -I https://your-production-domain.com/sitemap.xml # 200 OK
curl https://your-production-domain.com/api/resources/health  # 200 OK JSON
```

## 10. Google Search Console (Indexing)

1. Go to https://search.google.com/search-console/
2. Add property: `https://your-production-domain.com`
3. Verify ownership via DNS TXT record (recommended) or HTML file upload.
4. Submit sitemap: `https://your-production-domain.com/sitemap.xml`
5. Use "URL Inspection" to request indexing of the homepage.

**Indexing timeline:** Google typically indexes a new domain within **2–4 weeks**.
Re-indexing after changes takes a few days to two weeks. Indexing is
asynchronous — there is no instant guarantee.

**Privacy boundary:** Only `/`, `/login.html`, `/robots.txt`, and
`/sitemap.xml` are public. All `/api/**` endpoints require authentication.
Certificate names, expiry dates, emails, phone numbers, and alert data are
never exposed to crawlers.

## 11. Ongoing Operations

```bash
# View service logs
journalctl -u certtracker -f --since "1 hour ago"

# Restart after code changes
sudo systemctl restart certtracker

# Renew SSL certs (certbot adds a cron/timer automatically)
sudo certbot renew --quiet

# Monitor VM memory (free-tier)
free -h
```

## Security Checklist

- [ ] No secrets in Git — `.env` is VM-local only
- [ ] `cors.allowed.origins` set to production domain(s), not `*`
- [ ] `server.forward-headers-strategy=native` set for proxy IP forwarding
- [ ] MySQL accessed via dedicated app user (not `root`)
- [ ] SSH restricted to your IP (security list rule)
- [ ] SSL certificate auto-renewal configured
