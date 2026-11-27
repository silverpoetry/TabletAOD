#!/system/bin/sh
mod=${0%/*}
plugin_dir="$mod/system/product/app/TabletAOD"
plugin="$plugin_dir/TabletAOD.apk"
# A second dashboard can be open while a new APK is being copied.
exec 0<>"$mod/.control-lock" || exit 1
flock -x 0 || exit 1

manager() {
  CLASSPATH="$mod/prepare.jar" app_process /system/bin com.silverpoetry.tabletAOD.install.Manager "$mod" "$@"
}
report() {
  am broadcast --user current --receiver-foreground --receiver-registered-only -p "$1" -a com.silverpoetry.tabletAOD.STATUS 2>/dev/null |
    sed -n 's/.*data="\(v1 [^"]*\)".*/\1/p'
}

{
case "$1" in
  open-settings) am start --user current -a com.miui.aod.style_list >/dev/null ;;
  status) manager status "$(report com.android.systemui)" "$(report com.miui.aod)" "$(settings --user current get secure doze_always_on)" ;;
  app-info) am start --user current -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:com.miui.aod >/dev/null ;;
  plugin-on)
    mkdir -p "$plugin_dir" && cp -f "$mod/plugin.apk" "$plugin.tmp" &&
      chmod 0644 "$plugin.tmp" && chcon u:object_r:system_file:s0 "$plugin.tmp" && mv -f "$plugin.tmp" "$plugin"
    ;;
  plugin-off)
    rm -f "$plugin" && sh "$mod/uninstall.sh" schedule
    ;;
  browse|select) manager "$1" "$(am get-current-user)" "$2" ;;
  setup|mount-on|mount-off) manager "$@" ;;
  *) exit 2 ;;
esac
} </dev/null
