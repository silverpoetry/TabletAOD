#!/system/bin/sh
SKIPUNZIP=1

case "$(getprop ro.mi.os.version.name)" in
  OS4|OS4.*) ;;
  *) abort "此模块适用于 HyperOS 4。" ;;
esac

confirm() (
  ui_print "$1"
  ui_print "按音量 + 确认，音量 - 退出安装。"

  events="$TMPDIR/lcd-aod-volume"
  mkfifo "$events" || exit 1
  getevent -ql > "$events" 2>/dev/null &
  reader=$!
  trap 'kill "$reader" 2>/dev/null || :; wait "$reader" 2>/dev/null || :; rm -f "$events"' EXIT
  trap 'exit 1' HUP INT TERM
  while IFS= read -r event; do
    case "$event" in
      *KEY_VOLUMEUP*DOWN*) exit 0 ;;
      *KEY_VOLUMEDOWN*DOWN*) exit 1 ;;
    esac
  done < "$events"
  exit 1
)

if ! unzip -l "$ZIPFILE" aod.apk 2>/dev/null | grep -q '[[:space:]]aod\.apk$'; then
  ui_print "请先通过有权使用的来源准备并安装兼容的「息屏与锁屏编辑」(com.miui.aod)。"
  confirm "已安装息屏组件？" || abort "请装好息屏组件后重新安装模块。"
fi
ui_print "重启后请在 LSPosed 手动启用 TabletAOD。"
ui_print "作用域：系统界面 (com.android.systemui)、息屏与锁屏编辑 (com.miui.aod)。"
ui_print "从测试版升级时，请在 LSPosed 关闭旧的 HyperOS LCD AOD 或设备专用息屏插件。"
confirm "确认会在 LSPosed 手动启用插件与作用域？" || abort "已取消安装。"

unzip -oq "$ZIPFILE" -d "$MODPATH" || abort "无法解包模块。"
product="$MODPATH/system/product"
device=$(getprop ro.product.device)
state="/data/adb/$device-lcd-aod-state"
features="/product/etc/device_features/$device.xml"
if [ ! -f "$features" ]; then
  digest=$(printf '%s' "$device" | md5sum)
  features="/product/etc/device_features/${digest%% *}.xml"
fi
attention=0
if pm path com.xiaomi.aon | grep -q '^package:'; then
  attention=1
fi

mkdir -p "$state" && chmod 0700 "$state" || abort "无法创建息屏配置目录。"
CLASSPATH="$MODPATH/prepare.jar" app_process /system/bin com.silverpoetry.tabletAOD.install.Prepare \
  "$features" /product/overlay/DevicesAndroidOverlay.apk "$product" \
  "$state/framework-overlay.p12" "$attention" || abort "无法生成 ROM 的息屏资源。"

installed=/data/adb/modules/hyperos_lcd_aod
previous_aod=$(cat "$installed/aod-path" 2>/dev/null || :)
previous_aod=${previous_aod:-system/product/priv-app/MIUIAod/MIUIAod.apk}
aod_path=

if [ -f "$MODPATH/aod.apk" ]; then
  factory_apk=$(pm list packages -f --factory-only com.miui.aod |
    sed -n 's/^package:\(.*\.apk\)=com\.miui\.aod$/\1/p')
  case "$factory_apk" in
    /system/*) aod_path="system/${factory_apk#/system/}" ;;
    /*.apk) aod_path="system$factory_apk" ;;
    *) abort "无法定位 ROM 的 com.miui.aod，内置版需要覆盖原系统组件。" ;;
  esac
  mkdir -p "$MODPATH/$(dirname "$aod_path")" &&
    mv "$MODPATH/aod.apk" "$MODPATH/$aod_path" || abort "无法放置内置息屏组件。"
elif [ -f "$installed/$previous_aod" ] && [ ! -f "$installed/disable" ] &&
    [ ! -f "$installed/remove" ]; then
  # Keep the AOD APK already supplied by an earlier installation of this module.
  aod_path=$previous_aod
  mkdir -p "$MODPATH/$(dirname "$aod_path")" &&
    cp "$installed/$aod_path" "$MODPATH/$aod_path" || abort "无法沿用已安装的息屏组件。"
fi

if [ -n "$aod_path" ]; then
  printf '%s\n' "$aod_path" > "$MODPATH/aod-path" || abort "无法记录息屏组件路径。"
  aod_dir=$(dirname "$aod_path")
  case "${aod_dir##*/}" in
    app|priv-app) aod_cache_name=${aod_path##*/} ;;
    *) aod_cache_name=${aod_dir##*/} ;;
  esac
  printf '%s\n' "$aod_cache_name" > "$state/aod-cache-name" || abort "无法记录息屏缓存路径。"
fi

cache_dir=/data/adb/post-fs-data.d
mkdir -p "$cache_dir" &&
  install -m 0700 "$MODPATH/cache-transition.sh" "$cache_dir/hyperos-lcd-aod-cache.sh" ||
  abort "无法安装息屏缓存脚本。"
rm -f "$MODPATH/prepare.jar" "$MODPATH/cache-transition.sh" "$state/hyperos-cache-state"
set_perm_recursive "$MODPATH" 0 0 0755 0644
ui_print "安装完成。请重启，启用 LSPosed 插件与作用域，再重启一次。"
