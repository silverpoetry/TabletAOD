#!/system/bin/sh
SKIPUNZIP=1

case "$(getprop ro.mi.os.version.name)" in
  OS4|OS4.*) ;;
  *) abort "需要 HyperOS 4。" ;;
esac

installed=/data/adb/modules/hyperos_lcd_aod
check_previous() {
  for dir in /data/adb/modules/sheng_lcd_aod /data/adb/modules/turner_lcd_aod \
             /data/adb/modules_update/sheng_lcd_aod /data/adb/modules_update/turner_lcd_aod; do
    [ ! -f "$dir/module.prop" ] || abort "检测到旧模块 ${dir##*/}，请卸载并重启。"
  done
  if [ -f "$installed/remove" ] || { [ -f "$installed/module.prop" ] && [ ! -f "$installed/control.sh" ]; }; then
    abort "检测到旧版 TabletAOD，请在 KernelSU 卸载并重启。"
  fi
  if [ ! -f "$installed/module.prop" ] && [ -f /data/adb/post-fs-data.d/hyperos-lcd-aod-cache.sh ]; then
    abort "检测到旧版启动脚本，请完成旧模块卸载并重启。"
  fi
  packages=$(pm list packages)
  for pkg in local.sheng.aod local.turner.aod local.hyperos.aod com.silverpoetry.tabletAOD; do
    [ "$pkg" != com.silverpoetry.tabletAOD ] || [ ! -f "$installed/control.sh" ] || continue
    if printf '%s\n' "$packages" | grep -Fxq "package:$pkg"; then
      abort "检测到旧插件 $pkg，请卸载后再安装。"
    fi
  done
}
check_previous

volume_choice() (
  ui_print "$1"
  events="$TMPDIR/tabletaod-keys"
  mkfifo "$events" || exit 2
  getevent -ql > "$events" 2>/dev/null &
  reader=$!
  trap 'kill "$reader" 2>/dev/null || :; wait "$reader" 2>/dev/null || :; rm -f "$events"' EXIT
  trap 'exit 2' HUP INT TERM
  while IFS= read -r event; do
    case "$event" in
      *KEY_VOLUMEUP*DOWN*) exit 0 ;;
      *KEY_VOLUMEDOWN*DOWN*) exit 1 ;;
    esac
  done < "$events"
  exit 2
)

unzip -oq "$ZIPFILE" -d "$MODPATH" || abort "模块解压失败。"
if [ -f "$MODPATH/aod.apk" ]; then
  question="装载自带的手机版「息屏与锁屏编辑」？音量＋装载，音量－跳过。"
else
  question="装载手机版「息屏与锁屏编辑」？请将 APK 放入 Download，音量＋装载，音量－跳过。"
fi
editor=0
volume_choice "$question" && editor=1
[ "$?" != 2 ] || abort "无法读取音量键。"
plugin=0
volume_choice "安装 TabletAOD 插件？音量＋安装后去 LSPosed 启用，音量－跳过。" && plugin=1
[ "$?" != 2 ] || abort "无法读取音量键。"

device=$(getprop ro.product.device)
features="/product/etc/device_features/$device.xml"
if [ ! -f "$features" ]; then
  digest=$(printf '%s' "$device" | md5sum)
  features="/product/etc/device_features/${digest%% *}.xml"
fi
attention=0
pm path com.xiaomi.aon | grep -q '^package:' && attention=1
store="$MODPATH/private"
mkdir -p "$store" || abort "无法创建模块目录。"
# Reuse the signing identity when updating an already managed overlay.
if [ -f "$installed/private/framework-overlay.p12" ]; then
  cp "$installed/private/framework-overlay.p12" "$store/" || abort "无法复制覆层密钥。"
fi
CLASSPATH="$MODPATH/prepare.jar" app_process /system/bin com.silverpoetry.tabletAOD.install.Prepare \
  "$features" /product/overlay/DevicesAndroidOverlay.apk "$MODPATH/system/product" \
  "$store/framework-overlay.p12" "$attention" || abort "生成设备息屏配置失败。"

factory=$(pm list packages -f --factory-only com.miui.aod | sed -n 's/^package:\(.*\.apk\)=com\.miui\.aod$/\1/p')
case "$factory" in
  /system/*) target=${factory#/} ;;
  /product/*|/system_ext/*|/vendor/*|/odm/*) target="system$factory" ;;
  *) target= ;;
esac
printf '%s\n' "$target" > "$MODPATH/aod-path"
control() { sh "$MODPATH/control.sh" "$@"; }
msg=$(control setup "$editor" "$installed" 2>&1) || abort "$msg"
if [ "$plugin" = 1 ]; then
  control plugin-on || abort "放置 LSPosed 插件失败。"
fi
rm -f "$MODPATH/aod.apk"
cache_dir=/data/adb/post-fs-data.d
mkdir -p "$cache_dir" && install -m 0700 "$MODPATH/cache-transition.sh" "$cache_dir/hyperos-lcd-aod-cache.sh" ||
  abort "安装启动脚本失败。"
set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm_recursive "$store" 0 0 0700 0600
for name in control.sh boot-completed.sh uninstall.sh; do set_perm "$MODPATH/$name" 0 0 0755; done
