#!/usr/bin/env bash
# Build MIVA on your laptop and ship it to the home server.
# Matches Step 7 of "Home Workstation Hosting Setup — React + Spring Boot".
set -euo pipefail
# Server address: direct on the home network, through Cloudflare (Step 8) anywhere else
if ssh -o ConnectTimeout=3 -o BatchMode=yes ubuntuserver@192.168.1.129 true 2>/dev/null; then
  SERVER=ubuntuserver@192.168.1.129        # at home
else
  SERVER=ubuntuserver@ssh.miva-life.com   # anywhere else, through Cloudflare
fi
echo "Deploying to $SERVER"

# 1. Build
(cd frontend && npm ci && npm run build)
(cd backend && ./mvnw -q clean package)   # also runs the tests

# 2. Upload
rsync -az --delete frontend/dist/ "$SERVER":/var/www/miva/
scp backend/target/app.jar "$SERVER":/tmp/app.jar

# 3. Swap the jar and restart (asks for your sudo password)
ssh -t "$SERVER" 'chmod -R u=rwX,go=rX /var/www/miva \
  && sudo install -o miva -g miva -m 640 /tmp/app.jar /opt/miva/app.jar \
  && sudo systemctl restart miva \
  && sleep 5 && systemctl is-active miva'

echo "Deployed."