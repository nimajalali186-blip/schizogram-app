# SchizoGram Official (بر پایه سورس رسمی تلگرام ۱۲ / Teamgram)

این پکیج سبک، روی GitHub Actions به صورت **۱۰۰٪ رایگان** سورس رسمی `teamgram-android` (تلگرام نسخه ۱۲) رو کلون می‌کنه، اسم برنامه رو به **SchizoGram** و آیکونش رو به آواتار اختصاصی خودت تغییر می‌ده و فایل نصبی **`SchizoGram-Official.apk`** رو برات می‌سازه.

---

## ۱. ساخت APK از داخل ترموکس (۳۰ ثانیه کار)

فایل `SchizoGram_Official_Teamgram.zip` رو دانلود کن و داخل ترموکس این دستورات رو بزن:

```bash
cd ~/schizogram_app
rm -rf .github scripts assets server android
unzip -o /sdcard/Download/SchizoGram_Official_Teamgram.zip -d .
git add -A
git commit -m "Switch to official Telegram source (teamgram-android)"
git push origin main --force
```

بعدش برای دیدن وضعیت بیلد و دانلود خودکار APK روی گوشی:

```bash
gh run watch
gh run download --name SchizoGram-Official-APK -D /sdcard/Download/
```

فایل **`SchizoGram-Official.apk`** مستقیم میاد تو پوشه `Download` گوشیت و کنار تلگرام اصلی نصب می‌شه!

- **کد ورود در حالت تست رایگان:** `12345`

---

## ۲. روزِ نت ملی چطور به سرور ایران وصلش کنیم؟

1. روی کامپیوتر خونگی (ویندوز با Docker Desktop یا لینوکس) یا یه سرور ساعتی ایران، فقط این یک دستور رو اجرا کن:
   ```bash
   bash server/start_iran_server.sh
   ```
2. توی GitHub برو به تب **Actions** -> **`Build SchizoGram Official (Teamgram)`** -> دکمه **Run workflow**.
3. تو فیلد `server_host` آی‌پی یا دامنه سرور ایران رو بزن و اجرا کن.
4. APK جدید مستقیم به سرور شخصی خودتون وصل می‌شه!
