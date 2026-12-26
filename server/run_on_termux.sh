#!/data/data/com.termux/files/usr/bin/bash
set -e
echo "🚀 نصب و اجرای سرور اسکیزوگرام روی ترموکس (برای نت ملی / وای‌فای محلی)..."
pkg update -y && pkg install -y python
pip install --upgrade fastapi uvicorn websockets
IP=$(ifconfig 2>/dev/null | grep -Eo 'inet (addr:)?([0-9]*\.){3}[0-9]*' | grep -v '127.0.0.1' | head -n1 | awk '{print $2}')
echo "✅ سرور آماده است! آدرس اتصال در اپ SchizoGram:"
echo "   http://${IP:-127.0.0.1}:8765"
python3 main.py
