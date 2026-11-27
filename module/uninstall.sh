#!/system/bin/sh
# The mounted plugin disappears with the module. Remove a separately installed update after PM is ready.
pkg=com.silverpoetry.tabletAOD
job=/data/adb/service.d/tabletaod-remove-plugin.sh
if [ "$0" = "$job" ]; then
  while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 3; done
  mod=/data/adb/modules/hyperos_lcd_aod
  if [ ! -f "$mod/system/product/app/TabletAOD/TabletAOD.apk" ] || [ -f "$mod/remove" ]; then
    case "$(pm path "$pkg" | head -1)" in
      package:/data/app/*) pm uninstall "$pkg" >/dev/null || exit 1 ;;
    esac
  fi
  rm -f "$job"
  exit
fi
for apk in /data/app/*/"$pkg"-*/base.apk /data/app/"$pkg"-*/base.apk; do
  [ -f "$apk" ] || continue
  mkdir -p /data/adb/service.d && install -m 0700 "$0" "$job"
  exit $?
done
exit 0
