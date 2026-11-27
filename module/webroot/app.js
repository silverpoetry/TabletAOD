"use strict";

const el = id => document.getElementById(id);
const controller = "sh /data/adb/modules/hyperos_lcd_aod/control.sh";
let serial = 0;
let state;
let busy = false;

function command(args) {
  return new Promise((resolve, reject) => {
    if (!window.ksu?.exec) return reject(new Error("请从 KernelSU 打开 TabletAOD。"));
    const key = "tabletaod_" + serial++;
    window[key] = (code, out, err) => {
      delete window[key];
      if (Number(code)) reject(new Error((err || out || "操作失败").trim()));
      else resolve(String(out ?? "").trim());
    };
    try { window.ksu.exec(controller + " " + args, "{}", key); }
    catch (e) { delete window[key]; reject(e); }
  });
}

function message(text) {
  el("message").textContent = text;
  el("message").hidden = !text;
}

async function action(work) {
  if (busy) return;
  busy = true;
  document.querySelectorAll("main button").forEach(b => b.disabled = true);
  try { await work(); }
  catch (e) { message(e.message); }
  finally {
    busy = false;
    document.querySelectorAll("main button").forEach(b => b.disabled = false);
    el("mount").disabled = !state?.selected;
    el("apply").disabled = !el("files").querySelector(":checked");
  }
}

function render(s) {
  state = s;
  el("panel").hidden = false;
  el("version").textContent = "v" + s.version;
  el("renderer").textContent = s.renderer ? "支持息屏" : "缺少渲染服务";
  el("active").textContent = s.active ? s.active + (s.update ? " · Android 应用更新" : " · 系统分区") : "未安装";
  el("selected").textContent = s.selected || "未选择";
  el("mount").setAttribute("aria-checked", String(s.mount));
  el("mountState").textContent = !s.mount ? "使用系统当前版本" : s.update ? "Android 优先使用已安装的应用更新" :
    s.pending ? "重启后装载" : s.effective ? "当前使用所选 APK" : "未检测到所选 APK 生效";
  el("updateActions").hidden = !(s.mount && s.update);
  const loaded = text => text ? "已加载" : s.plugin ? "未收到进程回报" : "未安装";
  el("systemUI").textContent = loaded(s.systemUI);
  el("app").textContent = loaded(s.editor);
  el("pluginState").textContent = s.plannedPlugin === s.plugin ? (s.plugin ? "已安装" : "未安装") :
    (s.plannedPlugin ? "待重启安装" : "待重启卸载");
  el("plugin").textContent = s.plannedPlugin ? "卸载插件" : "安装插件";
  el("plugin").classList.toggle("danger", s.plannedPlugin);
  const ui = new Set(s.systemUI.split(" ")), app = new Set(s.editor.split(" "));
  const hook = (set, key) => set.has(key) ? "已匹配" : set.has("ready") ? "未匹配" : "待进程回报";
  const config = val => val === true ? "已开启" : val === false ? "未开启" : "未读到配置";
  function modes() {
    if (!s.renderer) return "缺少息屏服务";
    if (!app.has("ready")) return "待进程回报";
    return app.has("modes") && app.has("styles") ? "已匹配" : "未完全匹配";
  }
  const rows = [
    ["息屏显示", s.aod === false ? "系统未开放" : s.on ? "已开启" : "已关闭"],
    ["始终显示", modes()],
    ["与锁屏一致", hook(app, "linkage")],
    ["全屏息屏配置", config(s.fullscreen)],
    ["自动亮度", s.brightness && ui.has("brightness") ? "系统曲线已接入" : config(s.brightness)],
    ["LCD 显示适配", hook(ui, "lcd")],
    ["壁纸缩放", ui.has("frame") ? "已执行" : hook(ui, "wallpaper")],
    ["注视感知配置", config(s.attention)],
    ["智能显示超时关背光", hook(ui, "timeout")]
  ];
  el("features").replaceChildren(...rows.map(([name, value]) => {
    const row = document.createElement("div"), label = document.createElement("dt"), val = document.createElement("dd");
    label.textContent = name; val.textContent = value; row.append(label, val); return row;
  }));
  message(s.pending ? "更改将在重启后生效。" : "");
}

const refresh = async () => render(JSON.parse(await command("status")));
async function change(args) { await command(args); await refresh(); }
el("refresh").onclick = () => action(refresh);
el("mount").onclick = () => action(() => change(state.mount ? "mount-off" : "mount-on"));
el("appInfo").onclick = () => action(() => command("app-info"));
el("settings").onclick = () => action(() => command("open-settings"));
el("plugin").onclick = () => state.plannedPlugin ? el("remove").showModal() : action(() => change("plugin-on"));
el("remove").onclose = () => { if (el("remove").returnValue === "remove") action(() => change("plugin-off")); };

el("choose").onclick = () => action(async () => {
  const names = JSON.parse(await command("choices"));
  el("files").replaceChildren(...names.map((name, i) => {
    const label = document.createElement("label"), radio = document.createElement("input");
    radio.type = "radio"; radio.name = "apk"; radio.value = name; radio.checked = i === 0;
    label.append(radio, document.createTextNode(name)); return label;
  }));
  el("pickerInfo").textContent = names.length ? "Download" : "请先将手机版「息屏与锁屏编辑」APK 放入 Download。";
  el("picker").showModal();
});

el("apply").onclick = () => action(async () => {
  const name = el("files").querySelector(":checked").value;
  // Pass only hexadecimal bytes through the root shell. Keep the displayed filename intact.
  const arg = Array.from(new TextEncoder().encode(name), b => b.toString(16).padStart(2, "0")).join("");
  el("picker").close();
  await change("select " + arg);
});
message("正在读取平板状态…");
action(refresh);
