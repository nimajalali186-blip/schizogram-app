#!/usr/bin/env python3
"""
Patches the official teamgram/teamgram-android source into SchizoGram:
1. Rebrands AppName strings to SchizoGram (English + Persian).
2. Replaces all launcher icons & adaptive icons with SchizoGram's custom avatar.
3. Optionally patches ConnectionsManager.cpp to point to a custom Iran teamgram-server host/port.
"""
import os
import re
import shutil
import sys
from pathlib import Path

APP_NAME = "SchizoGram"
REPO_ROOT = Path(sys.argv[1]).resolve()
KIT_ROOT = Path(sys.argv[2]).resolve()
SERVER_HOST = os.environ.get("SERVER_HOST", "").strip()
SERVER_PORT = os.environ.get("SERVER_PORT", "10443").strip() or "10443"

print(f"[SchizoGram Patcher] Repo: {REPO_ROOT}")
print(f"[SchizoGram Patcher] Kit : {KIT_ROOT}")
print(f"[SchizoGram Patcher] Custom Server: {SERVER_HOST or '(default Teamgram Test Server)'}:{SERVER_PORT}")

# ---------------------------------------------------------------------------
# 1. Rebrand AppName in strings.xml
# ---------------------------------------------------------------------------
target_keys = ("AppName", "AppNameBeta", "AppNameShort", "AppNameRelease")
patched_xml = 0
for xml_path in REPO_ROOT.rglob("strings.xml"):
    if "/build/" in str(xml_path):
        continue
    try:
        text = xml_path.read_text(encoding="utf-8")
    except Exception:
        continue
    new_text = text
    for key in target_keys:
        new_text = re.sub(
            rf'(<string\s+name="{key}"[^>]*>)([^<]*)(</string>)',
            rf'\1{APP_NAME}\3',
            new_text,
        )
    if new_text != text:
        xml_path.write_text(new_text, encoding="utf-8")
        patched_xml += 1

print(f"[SchizoGram Patcher] Rebranded AppName in {patched_xml} strings.xml files.")

# ---------------------------------------------------------------------------
# 2. Replace Launcher Icons across all modules
# ---------------------------------------------------------------------------
icons_root = KIT_ROOT / "assets/icons"
densities = ["mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"]

res_dirs = []
for mod in ["TMessagesProj", "TMessagesProj_App", "TMessagesProj_AppStandalone"]:
    p = REPO_ROOT / mod / "src/main/res"
    if p.exists():
        res_dirs.append(p)

replaced_icons = 0
for res_dir in res_dirs:
    for density in densities:
        src_sq = icons_root / density / "ic_launcher.png"
        src_rd = icons_root / density / "ic_launcher_round.png"
        for prefix in ("mipmap", "drawable"):
            target_dir = res_dir / f"{prefix}-{density}"
            if not target_dir.exists():
                continue
            for fname in ("ic_launcher.png", "ic_launcher_dr.png", "ic_launcher_beta.png", "icon.png"):
                dst = target_dir / fname
                if dst.exists():
                    shutil.copy2(src_sq, dst)
                    replaced_icons += 1
            for fname in ("ic_launcher_round.png", "ic_launcher_round_dr.png"):
                dst = target_dir / fname
                if dst.exists():
                    shutil.copy2(src_rd, dst)
                    replaced_icons += 1
            # Also copy adaptive foreground PNG into drawable-xxxhdpi/nodpi if referenced
            fg_dst = target_dir / "ic_launcher_foreground.png"
            if fg_dst.exists():
                shutil.copy2(icons_root / "ic_launcher_foreground.png", fg_dst)
                replaced_icons += 1

    # Ensure adaptive icon foreground drawable exists in drawable-nodpi
    nodpi = res_dir / "drawable-nodpi"
    nodpi.mkdir(parents=True, exist_ok=True)
    shutil.copy2(icons_root / "ic_launcher_foreground.png", nodpi / "schizogram_adaptive_fg.png")

    # Override mipmap-anydpi-v26 adaptive launcher XMLs cleanly so Android 8-16 shows SchizoGram avatar
    anydpi = res_dir / "mipmap-anydpi-v26"
    if anydpi.exists():
        adaptive_xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/schizogram_adaptive_fg" />
    <foreground android:drawable="@drawable/schizogram_adaptive_fg" />
</adaptive-icon>
"""
        for xml_name in ("ic_launcher.xml", "ic_launcher_round.xml", "ic_launcher_dr.xml"):
            target_xml = anydpi / xml_name
            if target_xml.exists():
                target_xml.write_text(adaptive_xml, encoding="utf-8")
                replaced_icons += 1

print(f"[SchizoGram Patcher] Replaced {replaced_icons} launcher icon assets.")

# ---------------------------------------------------------------------------
# 3. Optional: Patch ConnectionsManager.cpp for custom Iran teamgram-server
# ---------------------------------------------------------------------------
if SERVER_HOST:
    conn_cpp = REPO_ROOT / "TMessagesProj/jni/tgnet/ConnectionsManager.cpp"
    if not conn_cpp.exists():
        print(f"[SchizoGram Patcher] WARNING: {conn_cpp} not found!")
    else:
        cpp_text = conn_cpp.read_text(encoding="utf-8")
        # Teamgram patches initDatacenters() with addAddressAndPort("...", 10443, ...)
        # Replace IPv4/host literals inside addAddressAndPort(...) calls within initDatacenters()
        init_idx = cpp_text.find("void ConnectionsManager::initDatacenters()")
        if init_idx != -1:
            end_idx = cpp_text.find("\nvoid ConnectionsManager::", init_idx + 10)
            if end_idx == -1:
                end_idx = len(cpp_text)
            block = cpp_text[init_idx:end_idx]
            new_block, count = re.subn(
                r'(addAddressAndPort\(\s*")([^"]+)("\s*,\s*)(\d+)',
                rf'\g<1>{SERVER_HOST}\g<3>{SERVER_PORT}',
                block,
            )
            if count > 0:
                cpp_text = cpp_text[:init_idx] + new_block + cpp_text[end_idx:]
                conn_cpp.write_text(cpp_text, encoding="utf-8")
                print(f"[SchizoGram Patcher] Patched {count} datacenter address(es) -> {SERVER_HOST}:{SERVER_PORT}")
            else:
                print("[SchizoGram Patcher] WARNING: No addAddressAndPort() calls matched in initDatacenters().")
        else:
            print("[SchizoGram Patcher] WARNING: initDatacenters() not found in ConnectionsManager.cpp.")
else:
    print("[SchizoGram Patcher] Keeping default Teamgram Test Server (free test mode).")
