#!/usr/bin/env bash
set -e
echo "🇮🇷 نصب سرور اختصاصی SchizoGram روی سرور ایران (نت ملی)..."
apt-get update -y && apt-get install -y python3 python3-pip python3-venv
mkdir -p /opt/schizogram
cp main.py requirements.txt /opt/schizogram/
cd /opt/schizogram
python3 -m venv venv
./venv/bin/pip install -r requirements.txt

cat << 'EOF' > /etc/systemd/system/schizogram.service
[Unit]
Description=SchizoGram Relay Server v2.0
After=network.target

[Service]
WorkingDirectory=/opt/schizogram
ExecStart=/opt/schizogram/venv/bin/python /opt/schizogram/main.py
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now schizogram
IP=$(curl -s ifconfig.me || hostname -I | awk '{print $1}')
echo "✅ سرور اسکیزوگرام روی پورت 8765 روشن شد!"
echo "آدرس اتصال برای وارد کردن در اپ: http://${IP}:8765"
