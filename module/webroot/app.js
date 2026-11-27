"use strict";

const el = id => document.getElementById(id);
const controller = "sh /data/adb/modules/hyperos_lcd_aod/control.sh";
let serial = 0;
let state;
let busy = false;
let folders = [];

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
  catch (e) {
    if (el("picker").open) {
      el("pickerError").textContent = e.message;
      el("pickerError").hidden = false;
    } else message(e.message);
  }
  finally {
    busy = false;
    document.querySelectorAll("main button").forEach(b => b.disabled = false);
    el("mount").disabled = !state?.selected;
    el("apply").disabled = !el("files").querySelector(":checked");
    el("up").disabled = !folders.length;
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
  el("systemUI").textContent = s.systemUI ? "已加载" : s.plugin ? "未确认加载，请检查作用域" : "未安装";
  el("app").textContent = s.editor ? "已加载" : s.plugin ? "打开息屏设置后刷新" : "未安装";
  el("pluginState").textContent = s.plannedPlugin === s.plugin ? (s.plugin ? "已安装" : "未安装") :
    (s.plannedPlugin ? "待重启安装" : "待重启卸载");
  el("plugin").textContent = s.plannedPlugin ? "卸载插件" : "安装插件";
  el("plugin").classList.toggle("danger", s.plannedPlugin);
  const ui = new Set(s.systemUI.split(" ")), app = new Set(s.editor.split(" "));
  const hook = (set, key) => set.has(key) ? "已匹配" : set.has("ready") ? "未匹配" : "未确认加载";
  const config = val => val === true ? "已开启" : val === false ? "未开启" : "未读到配置";
  function editorFeature(key, needsStyles = false) {
    if (!s.renderer) return "缺少息屏服务";
    const runtime = ui.has(key);
    const settings = app.has(key) && (!needsStyles || app.has("styles"));
    if (runtime && settings) return "息屏与设置页均已匹配";
    if (runtime) return app.has("ready") ? "息屏已匹配 · 设置页未完全匹配" : "息屏已匹配";
    if (settings) return "设置页已匹配 · 息屏待确认";
    return hook(ui, key);
  }
  const rows = [
    ["息屏显示", s.aod === false ? "系统未开放" : s.on === null ? "读取失败" : s.on ? "已开启" : "已关闭"],
    ["始终显示", editorFeature("modes", true)],
    ["与锁屏一致", editorFeature("linkage")],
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

async function browse(path) {
  el("pickerError").hidden = true;
  const id = path.at(-1)?.id || "";
  const data = JSON.parse(await command("browse " + shellId(id)));
  folders = path;
  el("pickerInfo").textContent = path.length ? path.map(folder => folder.name).join(" / ") : data.name;
  const files = el("files");
  files.replaceChildren();
  if (!data.entries.length) {
    const empty = document.createElement("p");
    empty.textContent = "此目录没有 APK。";
    files.append(empty);
  }
  for (const entry of data.entries) {
    if (entry.directory) {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "folder";
      button.textContent = entry.name;
      button.onclick = () => action(() => browse([...folders, entry]));
      files.append(button);
    } else {
      const label = document.createElement("label");
      const radio = document.createElement("input");
      radio.type = "radio";
      radio.name = "apk";
      radio.value = entry.id;
      radio.onchange = () => { el("apply").disabled = false; };
      label.append(radio, document.createTextNode(entry.name));
      files.append(label);
    }
  }
  files.scrollTop = 0;
}

// Both directions send paths as hexadecimal so filenames are never interpreted by the shell.
function shellId(id) {
  if (!/^(?:[a-f0-9]{2})*$/.test(id)) throw new Error("文件路径无效。");
  return id || "''";
}

el("choose").onclick = () => action(async () => {
  await browse([]);
  el("picker").showModal();
});
el("up").onclick = () => action(() => browse(folders.slice(0, -1)));
el("apply").onclick = () => action(async () => {
  el("pickerError").hidden = true;
  const id = el("files").querySelector(":checked").value;
  await command("select " + shellId(id));
  el("picker").close();
  await refresh();
});
message("正在读取平板状态…");
action(refresh);
