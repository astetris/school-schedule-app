import os, re, shutil

java_root = os.path.join("android", "app", "src", "main", "java")
main_act_path = None
for root, _, files in os.walk(java_root):
    if "MainActivity.java" in files:
        main_act_path = os.path.join(root, "MainActivity.java")
        break

if not main_act_path:
    raise RuntimeError("MainActivity.java が見つかりませんでした。")

with open(main_act_path, "r", encoding="utf-8") as f:
    orig_main = f.read()

m = re.search(r"package\s+([a-zA-Z0-9_.]+);", orig_main)
if not m:
    raise RuntimeError("MainActivity.java からパッケージ名を取得できませんでした。")
pkg_name = m.group(1)
pkg_dir = os.path.dirname(main_act_path)
print("Detected Android package:", pkg_name, "->", pkg_dir)

for fname in ["MainActivity.java", "WidgetBridgePlugin.java", "TodayWidgetProvider.java"]:
    with open(os.path.join("android-widget", fname), "r", encoding="utf-8") as f:
        code = f.read().replace("__PACKAGE_NAME__", pkg_name)
    with open(os.path.join(pkg_dir, fname), "w", encoding="utf-8", newline="\n") as f:
        f.write(code)

res_root = os.path.join("android", "app", "src", "main", "res")
for sub, fname in [
    ("drawable", "widget_bg.xml"),
    ("drawable", "widget_badge_bg.xml"),
    ("drawable", "widget_item_bg.xml"),
    ("drawable", "widget_accent_bar.xml"),
    ("layout", "widget_today_schedule.xml"),
    ("xml", "today_widget_info.xml"),
]:
    dst_dir = os.path.join(res_root, sub)
    os.makedirs(dst_dir, exist_ok=True)
    shutil.copyfile(os.path.join("android-widget", fname), os.path.join(dst_dir, fname))

manifest_path = os.path.join("android", "app", "src", "main", "AndroidManifest.xml")
with open(manifest_path, "r", encoding="utf-8") as f:
    manifest = f.read()

if "TodayWidgetProvider" not in manifest:
    receiver_xml = '''
        <receiver
            android:name=".TodayWidgetProvider"
            android:exported="true"
            android:label="時間割プロ 今日の予定">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
                <action android:name="android.intent.action.DATE_CHANGED" />
                <action android:name="android.intent.action.TIME_SET" />
                <action android:name="android.intent.action.TIMEZONE_CHANGED" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/today_widget_info" />
        </receiver>
    </application>'''
    if "</application>" not in manifest:
        raise RuntimeError("AndroidManifest.xml に </application> が見つかりません。")
    manifest = manifest.replace("</application>", receiver_xml, 1)
    with open(manifest_path, "w", encoding="utf-8", newline="\n") as f:
        f.write(manifest)

print("✅ Androidウィジェットの組み込みが完了しました！")
