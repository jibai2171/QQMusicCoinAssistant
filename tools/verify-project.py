#!/usr/bin/env python3
"""Offline source checks for QQMusicCoinAssistant; does not replace Android compilation."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
required = [
    ROOT / "app/src/main/AndroidManifest.xml",
    ROOT / "app/src/main/res/xml/accessibility_service_config.xml",
    ROOT / "app/src/main/res/values/styles.xml",
]
for path in required:
    ET.parse(path)

build = (ROOT / "app/build.gradle").read_text(encoding="utf-8")
readme = (ROOT / "README.md").read_text(encoding="utf-8")
activity = (ROOT / "app/src/main/java/com/example/qqmusicassistant/MainActivity.java").read_text(encoding="utf-8")
service = (ROOT / "app/src/main/java/com/example/qqmusicassistant/TaskAssistService.java").read_text(encoding="utf-8")
reminder = (ROOT / "app/src/main/java/com/example/qqmusicassistant/ReminderReceiver.java").read_text(encoding="utf-8")
workflow = (ROOT / ".github/workflows/build-apk.yml").read_text(encoding="utf-8")

assert re.search(r"versionCode\s+23\b", build)
assert re.search(r"versionName\s+'2.2.0'", build)
assert readme.startswith("# QQ音乐金币助手 V2.2.0")
assert "## V2.2.0 修订" in readme
assert "QQMusicCoinAssistant-V2.2.0-apk" in readme
assert "QQMusicCoinAssistant-V2.0.0-apk" not in readme
assert "V2.2.0" in activity
assert "TimePickerDialog" in activity and "chooseReminderTime" in activity
assert 'prefs.getInt("reminder_hour", 10)' in activity
assert 'prefs.getInt("reminder_minute", 0)' in activity
assert 'prefs.getInt("reminder_hour", 10)' in reminder
assert 'prefs.getInt("reminder_minute", 0)' in reminder
assert "JavaVersion.VERSION_17" in build
assert "Type.displayCutout()" in activity
assert "assembleDebug" in workflow and "app/build/outputs/apk/debug/app-debug.apk" in workflow
assert "sha256sum" in workflow
assert "versionCode: 23" in readme
assert "versionName: 2.2.0" in readme
assert "versionCode：16" not in readme
assert "pull_request:" in workflow
assert "QQMusicCoinAssistant-V2.2.0-apk" in workflow
manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
android_ns = "{http://schemas.android.com/apk/res/android}"
permissions = {node.attrib.get(android_ns + "name") for node in manifest.findall("uses-permission")}
assert "android.permission.POST_NOTIFICATIONS" in permissions
assert '"com.tencent.qqmusic"' in service
assert "lastScan = now" in service
assert "root.getPackageName()" in service
assert "MAX_NODES_PER_SCAN = 500" in service
assert "visitedNodes[0] >= MAX_NODES_PER_SCAN" in service
assert "appendBounded(out, text)" in service and "appendBounded(out, description)" in service
assert "finally {\n            root.recycle();" in service
# Keep the accessibility observer read-only: no UI action or media-control calls.
for forbidden in ("ACTION_CLICK", "performAction(", "dispatchGesture(", "MediaController", "startActivity("):
    assert forbidden not in service, f"Unexpected interaction API in observer: {forbidden}"
# Validate every Java source has balanced delimiters after stripping comments and strings.
for java_file in (ROOT / "app/src/main/java").rglob("*.java"):
    source = java_file.read_text(encoding="utf-8")
    cleaned = re.sub(r"""//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'""", "", source, flags=re.S)
    for opening, closing in (("{", "}"), ("(", ")"), ("[", "]")):
        depth = 0
        for char in cleaned:
            if char == opening: depth += 1
            elif char == closing:
                depth -= 1
                assert depth >= 0, f"Unbalanced {closing} in {java_file}"
        assert depth == 0, f"Unbalanced {opening}{closing} in {java_file}"

print("Source checks passed: XML, Java delimiters, synchronized version metadata, Java 17, edge-to-edge cutout insets, notification permission, CI checksum/output path, bounded throttled read-only observer and active-window package validation.")
