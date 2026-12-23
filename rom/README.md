# ROM me lagana (order zaroori hai)

## 1. Pehle purane engine ke SAARE hooks hatao
framework.jar (`View.draw`, `ViewRootImpl`, `drawableHotspotChanged` ...), SystemUI aur Settings me jahan bhi
`Lcom/thunder/glass/` call hai wo smali stock par wapas lao. `grep -r "com/thunder/glass" <smali folders>` khali hona chahiye
(Launcher3 ko chhor kar). **Uske baad hi** framework.jar se engine wali classesN.dex hatao.
Ek bhi hook reh gaya to NoClassDefFoundError aur bootloop.

## 2. Launcher3
- Hooks ka naam badlo (methods aur signatures same hain):
  `find . -name '*.smali' -exec sed -i 's#Lcom/thunder/glass/GlassEngine;#Lcom/thunder/launcher/hook/ThunderHooks;#g' {} +`
  phir `grep -r "com/thunder/glass" .` check karo.
- `thunder-hooks.dex` ko Launcher3.apk me agli khali `classesN.dex` bana kar dalo.
- AndroidManifest: agar `com.thunder.glass.badge.BadgeProvider` declared hai to naam
  `com.thunder.launcher.hook.BadgeProvider` karo (warna launcher start par crash). `BadgeReceiver` declared hai to wo entry hata do.
- Manifest me ye permissions honi chahiye: READ_FRAME_BUFFER, WRITE_SETTINGS, DELETE_PACKAGES, REQUEST_DELETE_PACKAGES, BIND_APPWIDGET, QUERY_ALL_PACKAGES.

## 3. App aur XML
- `ThunderLauncher.apk` (platform signed) -> `/system_ext/priv-app/ThunderLauncher/`
- `rom/system_ext/etc/...` ki teen XML usi path par. Permission 0644.
- Launcher3 ka package alag ho to XML me `com.android.launcher3` badlo. Launcher3 /system ya /product me ho to uska
  privapp block usi partition ki XML me rakho.

## Permissions ke bare me
`READ_FRAME_BUFFER` (glass ka capture) privapp XML se nahi milta: platform signature ya recents component (Quickstep) chahiye.
Check: `adb shell dumpsys package com.android.launcher3 | grep READ_FRAME_BUFFER`

## Test
`adb logcat -s ThunderLauncher` ; app update ke baad launcher restart: `adb shell am force-stop com.android.launcher3`
