#!/usr/bin/env python3
import copy, json, os, re, shutil, struct, sys, zlib
from pathlib import Path

APP_NAME = "SchizoGram"
CUSTOM_PKG = "com.schizogram.messenger"
REPO_ROOT = Path(sys.argv[1]).resolve()
KIT_ROOT = Path(sys.argv[2]).resolve()
BUILD_MODE = os.environ.get("BUILD_MODE", "telegram").strip()
SERVER_HOST = os.environ.get("SERVER_HOST", "").strip()
SERVER_PORT = os.environ.get("SERVER_PORT", "10443").strip() or "10443"

if BUILD_MODE == "telegram":
    gp = REPO_ROOT / "gradle.properties"
    if gp.exists():
        txt = gp.read_text(encoding="utf-8")
        txt = re.sub(r'^APP_PACKAGE=.*$', f'APP_PACKAGE={CUSTOM_PKG}', txt, flags=re.M)
        gp.write_text(txt, encoding="utf-8")

# نگه داشتن همه‌ی پکیج‌های اصلی + اضافه کردن پکیج اسکیزوگرام در google-services.json
for gs in REPO_ROOT.rglob("google-services.json"):
    try:
        data = json.loads(gs.read_text(encoding="utf-8"))
        clients = data.get("client") or []
        existing = {
            c.get("client_info", {}).get("android_client_info", {}).get("package_name")
            for c in clients if isinstance(c, dict)
        }
        if clients:
            base_client = clients[0]
            for pkg in ("org.telegram.messenger", "org.telegram.messenger.beta", "org.telegram.messenger.web", CUSTOM_PKG, f"{CUSTOM_PKG}.beta"):
                if pkg not in existing:
                    cloned = copy.deepcopy(base_client)
                    cloned.setdefault("client_info", {}).setdefault("android_client_info", {})["package_name"] = pkg
                    clients.append(cloned)
                    existing.add(pkg)
            data["client"] = clients
            gs.write_text(json.dumps(data, indent=2), encoding="utf-8")
    except Exception as e:
        print(f"Warn patching {gs}: {e}")

# محدود کردن بیلد NDK به arm64-v8a برای سرعت ۳ تا ۴ برابری
for bg in (REPO_ROOT / "TMessagesProj/build.gradle", REPO_ROOT / "TMessagesProj_App/build.gradle"):
    if bg.exists():
        btxt = bg.read_text(encoding="utf-8")
        new_btxt = re.sub(r'abiFilters\s+[^\n}]+', 'abiFilters "arm64-v8a"', btxt)
        if new_btxt != btxt:
            bg.write_text(new_btxt, encoding="utf-8")

target_keys = ("AppName", "AppNameBeta", "AppNameShort", "AppNameRelease", "Page1Title")
for xml_path in REPO_ROOT.rglob("strings.xml"):
    if "/build/" in str(xml_path):
        continue
    try:
        text = xml_path.read_text(encoding="utf-8")
    except Exception:
        continue
    new_text = text
    for key in target_keys:
        new_text = re.sub(rf'(<string\s+name="{key}"[^>]*>)([^<]*)(</string>)', rf'\1{APP_NAME}\3', new_text)
    new_text = new_text.replace("Teamgram", APP_NAME)
    if new_text != text:
        xml_path.write_text(new_text, encoding="utf-8")

def _transparent_png() -> bytes:
    def _chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", 1, 1, 8, 6, 0, 0, 0)
    idat = zlib.compress(b"\x00\x00\x00\x00\x00")
    return b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", ihdr) + _chunk(b"IDAT", idat) + _chunk(b"IEND", b"")

icons_root = KIT_ROOT / "assets/icons"
densities = ["mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"]
res_dirs = [REPO_ROOT / m / "src/main/res" for m in ("TMessagesProj", "TMessagesProj_App", "TMessagesProj_AppStandalone") if (REPO_ROOT / m / "src/main/res").exists()]
round_avatar = icons_root / "xxxhdpi/ic_launcher_round.png"
transparent_bytes = _transparent_png()

for res_dir in res_dirs:
    for density in densities:
        src_sq = icons_root / density / "ic_launcher.png"
        src_rd = icons_root / density / "ic_launcher_round.png"
        for prefix in ("mipmap", "drawable"):
            target_dir = res_dir / f"{prefix}-{density}"
            if not target_dir.exists():
                continue
            for fname in ("ic_launcher.png", "ic_launcher_dr.png", "ic_launcher_beta.png", "icon.png"):
                if (target_dir / fname).exists():
                    shutil.copy2(src_sq, target_dir / fname)
            for fname in ("ic_launcher_round.png", "ic_launcher_round_dr.png"):
                if (target_dir / fname).exists():
                    shutil.copy2(src_rd, target_dir / fname)
            if (target_dir / "ic_launcher_foreground.png").exists():
                shutil.copy2(icons_root / "ic_launcher_foreground.png", target_dir / "ic_launcher_foreground.png")

    nodpi = res_dir / "drawable-nodpi"
    nodpi.mkdir(parents=True, exist_ok=True)
    shutil.copy2(icons_root / "ic_launcher_foreground.png", nodpi / "schizogram_adaptive_fg.png")

    anydpi = res_dir / "mipmap-anydpi-v26"
    if anydpi.exists():
        adaptive_xml = '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@drawable/schizogram_adaptive_fg" />\n    <foreground android:drawable="@drawable/schizogram_adaptive_fg" />\n</adaptive-icon>\n'
        for xml_name in ("ic_launcher.xml", "ic_launcher_round.xml", "ic_launcher_dr.xml"):
            if (anydpi / xml_name).exists():
                (anydpi / xml_name).write_text(adaptive_xml, encoding="utf-8")

    for png in res_dir.rglob("*.png"):
        name = png.name.lower()
        if any(k in name for k in ("intro_tg_sphere", "logo_middle")):
            shutil.copy2(round_avatar, png)
        elif "intro_tg_plane" in name:
            png.write_bytes(transparent_bytes)

if BUILD_MODE == "teamgram" and SERVER_HOST:
    conn_cpp = REPO_ROOT / "TMessagesProj/jni/tgnet/ConnectionsManager.cpp"
    if conn_cpp.exists():
        cpp_text = conn_cpp.read_text(encoding="utf-8")
        init_idx = cpp_text.find("void ConnectionsManager::initDatacenters()")
        if init_idx != -1:
            end_idx = cpp_text.find("\nvoid ConnectionsManager::", init_idx + 10)
            if end_idx == -1:
                end_idx = len(cpp_text)
            block = cpp_text[init_idx:end_idx]
            new_block, count = re.subn(r'(addAddressAndPort\(\s*")([^"]+)("\s*,\s*)(\d+)', rf'\g<1>{SERVER_HOST}\g<3>{SERVER_PORT}', block)
            if count > 0:
                conn_cpp.write_text(cpp_text[:init_idx] + new_block + cpp_text[end_idx:], encoding="utf-8")
