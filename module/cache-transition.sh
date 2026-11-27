#!/system/bin/sh
# PackageManager can keep the parsed APK when a mount at the same path is removed.
state="/data/adb/$(getprop ro.product.device)-lcd-aod-state"
module=/data/adb/modules/hyperos_lcd_aod
pending=/data/adb/modules_update/hyperos_lcd_aod
stamp="$state/hyperos-cache-state"

active=stock
if [ -f "$pending/module.prop" ]; then
  active=$(sed -n 's/^versionCode=//p' "$pending/module.prop")
elif [ -f "$module/module.prop" ] && [ ! -f "$module/disable" ] && [ ! -f "$module/remove" ]; then
  active=$(sed -n 's/^versionCode=//p' "$module/module.prop")
fi

if [ "$active" != "$(cat "$stamp" 2>/dev/null)" ]; then
  aod_name=$(cat "$state/aod-cache-name" 2>/dev/null || :)
  rm -f /data/system/package_cache/*/DevicesAndroidOverlay.apk-[0-9]* \
        /data/system/package_cache/*/DevicesAndroidOverlay-[0-9]* \
        /data/system/package_cache/*/HyperosLcdAod-[0-9]* \
        /data/system/package_cache/*/TabletAOD-[0-9]* \
        /data/system/package_cache/*/"${aod_name:-MIUIAod}"-[0-9]* || exit 1
  printf '%s\n' "$active" > "$stamp" || exit 1
fi

if [ ! -d "$pending" ] && { [ ! -d "$module" ] || [ -f "$module/remove" ]; }; then
  rm -f /data/adb/post-fs-data.d/hyperos-lcd-aod-cache.sh
fi
