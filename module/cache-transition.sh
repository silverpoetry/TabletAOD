#!/system/bin/sh
# PackageManager caches parsed system APKs by path across boots.
mod=/data/adb/modules/hyperos_lcd_aod
pending=/data/adb/modules_update/hyperos_lcd_aod
stamp=/data/adb/tabletaod-cache-state
[ ! -f "$pending/module.prop" ] || mod=$pending
layout=stock
name=$(sed -n '2p' "$stamp" 2>/dev/null)
if [ -f "$mod/module.prop" ] && [ ! -f "$mod/disable" ] && [ ! -f "$mod/remove" ]; then
  path=$(cat "$mod/aod-path" 2>/dev/null)
  if [ -n "$path" ]; then
    parent=${path%/*}
    case "${parent##*/}" in app|priv-app) name=${path##*/} ;; *) name=${parent##*/} ;; esac
  fi
  editor=off
  [ -z "$path" ] || [ ! -f "$mod/$path" ] || editor=$(stat -c '%i:%s:%Y' "$mod/$path")
  plugin=off
  [ ! -f "$mod/system/product/app/TabletAOD/TabletAOD.apk" ] || plugin=on
  layout="$(sed -n 's/^versionCode=//p' "$mod/module.prop") $editor $plugin"
  printf '%s\n' "$layout" > "$mod/boot-layout"
fi
if [ "$layout" != "$(head -n 1 "$stamp" 2>/dev/null)" ]; then
  rm -f /data/system/package_cache/*/DevicesAndroidOverlay.apk-[0-9]* \
        /data/system/package_cache/*/DevicesAndroidOverlay-[0-9]* \
        /data/system/package_cache/*/TabletAOD-[0-9]* \
        /data/system/package_cache/*/"${name:-MIUIAod}"-[0-9]* || exit 1
  printf '%s\n%s\n' "$layout" "$name" > "$stamp"
fi
if [ ! -f "$mod/module.prop" ] || [ -f "$mod/remove" ]; then
  rm -f "$stamp" /data/adb/post-fs-data.d/hyperos-lcd-aod-cache.sh
fi
