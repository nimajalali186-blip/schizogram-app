#!/usr/bin/env bash
set -euo pipefail

echo "=== SchizoGram Iran Server (teamgram-server) One-Command Setup ==="

if ! command -v docker >/dev/null 2>&1; then
  echo "[1/4] Installing Docker..."
  curl -fsSL https://get.docker.com | sh
fi

if [ ! -d "teamgram-server" ]; then
  echo "[2/4] Cloning teamgram-server..."
  git clone --depth 1 https://github.com/teamgram/teamgram-server.git
fi

cd teamgram-server

echo "[3/4] Starting dependency stack (MySQL, Redis, etcd, Kafka, MinIO)..."
docker compose -f docker-compose-env.yaml up -d

echo "Waiting 25 seconds for databases and buckets to initialize..."
sleep 25

echo "[4/4] Starting teamgram-server..."
docker compose up -d

PUBLIC_IP=$(curl -s --max-time 5 ifconfig.me || echo "YOUR_IRAN_IP")
echo ""
echo "================================================================"
echo "SchizoGram Server is RUNNING!"
echo "Server Address : ${PUBLIC_IP}"
echo "Default Port   : 10443 (open TCP 10443 in firewall / modem)"
echo "Login Code     : 12345 (default teamgram test code)"
echo "================================================================"
echo "Next: In GitHub Actions -> 'Build SchizoGram Official (Teamgram)'"
echo "-> Run workflow -> enter server_host=${PUBLIC_IP} -> download APK!"
