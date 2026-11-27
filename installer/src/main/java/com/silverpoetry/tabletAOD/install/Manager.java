package com.silverpoetry.tabletAOD.install;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.system.Os;
import android.system.StructStat;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Properties;
import org.json.JSONObject;

public final class Manager {
    private static final String PLUGIN = "com.silverpoetry.tabletAOD";
    private final EditorFiles editor;

    private Manager(Path module) throws Exception {
        if (Looper.myLooper() == null) Looper.prepareMainLooper();
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        Object thread = activityThread.getMethod("systemMain").invoke(null);
        Context context = (Context) activityThread.getMethod("getSystemContext").invoke(thread);
        editor = new EditorFiles(module, context.getPackageManager());
    }

    public static void main(String[] args) {
        try {
            Manager m = new Manager(Paths.get(args[0]));
            switch (args[1]) {
                case "setup": m.editor.setup("1".equals(args[2]), Paths.get(args[3])); break;
                case "browse": System.out.println(m.editor.browse(args[2], args[3])); break;
                case "select": m.editor.select(args[2], args[3]); break;
                case "mount-on": m.editor.setEnabled(true); break;
                case "mount-off": m.editor.setEnabled(false); break;
                case "status": System.out.println(m.status(args[2], args[3], args[4])); break;
                default: throw new IllegalArgumentException("未知操作。");
            }
        } catch (Exception e) {
            System.err.println(e.getMessage() != null ? e.getMessage() : e.toString());
            System.exit(1);
        }
        System.exit(0);
    }

    static String read(Path path) throws java.io.IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private PackageInfo installed(String name) {
        try { return editor.pm.getPackageInfo(name, 0); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    private static boolean sameContents(Path left, Path right) throws Exception {
        if (!Files.isRegularFile(right) || Files.size(left) != Files.size(right)) return false;
        if (Files.isSameFile(left, right)) return true;
        try (InputStream a = new BufferedInputStream(Files.newInputStream(left));
             InputStream b = new BufferedInputStream(Files.newInputStream(right))) {
            byte[] x = new byte[65536], y = new byte[65536];
            int n;
            while ((n = a.readNBytes(x, 0, x.length)) > 0) {
                if (b.readNBytes(y, 0, n) != n || !Arrays.equals(x, 0, n, y, 0, n)) return false;
            }
        }
        return true;
    }

    private static Object feature(String name) {
        try {
            return Class.forName("miui.util.FeatureParser").getMethod("getBoolean", String.class, boolean.class)
                    .invoke(null, name, false);
        } catch (ReflectiveOperationException e) { return JSONObject.NULL; }
    }

    private JSONObject status(String ui, String app, String aodOn) throws Exception {
        Path module = editor.module;
        Path prop = module.resolve("module.prop");
        Properties metadata = new Properties();
        try (java.io.Reader reader = Files.newBufferedReader(prop)) { metadata.load(reader); }
        PackageInfo active = installed(EditorFiles.PACKAGE);
        PackageInfo selected = editor.info(editor.selected());
        boolean renderer = !editor.pm.queryIntentServices(new Intent(EditorFiles.ACTION)
                .setPackage(EditorFiles.PACKAGE), PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE).isEmpty();
        boolean plannedPlugin = Files.isRegularFile(module.resolve("system/product/app/TabletAOD/TabletAOD.apk"));
        boolean mount = editor.enabled();
        String editorStamp = "off";
        if (mount) {
            StructStat st = Os.stat(editor.target.toString());
            editorStamp = st.st_ino + ":" + st.st_size + ":" + st.st_mtime;
        }
        String layout = metadata.getProperty("versionCode") + " " + editorStamp + " " + (plannedPlugin ? "on" : "off");
        Path bootLayout = module.resolve("boot-layout");
        boolean pending = !Files.exists(bootLayout) || !read(bootLayout).trim().equals(layout);
        String source = active == null ? "" : active.applicationInfo.sourceDir;
        boolean update = source.startsWith("/data/");
        boolean effective = mount && !update && !source.isEmpty() && sameContents(editor.target, Paths.get(source));
        String loaded = !ui.isEmpty() && !app.isEmpty() ? "两个作用域已加载" :
                !ui.isEmpty() ? "系统界面已加载" : !app.isEmpty() ? "锁屏编辑已加载" :
                installed(PLUGIN) == null ? "未安装" : "未确认加载";
        String summary = "锁屏编辑" + (renderer ? "支持息屏" : "缺少息屏服务") + " · LSPosed " + loaded;
        if (pending) summary += " · 待重启";
        if (!metadata.getProperty("description", "").equals(summary)) {
            String text = read(prop).replaceFirst("(?m)^description=.*$", "description=" + summary);
            Path tmp = Files.createTempFile(module, ".prop-", ".tmp");
            try {
                Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
                Os.chmod(tmp.toString(), 0644);
                Files.move(tmp, prop, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally { Files.deleteIfExists(tmp); }
        }
        return new JSONObject().put("version", metadata.getProperty("version"))
                .put("active", active == null ? "" : active.versionName).put("renderer", renderer)
                .put("selected", selected == null ? "" : selected.versionName).put("mount", mount)
                .put("effective", effective).put("update", update).put("pending", pending)
                .put("plugin", installed(PLUGIN) != null).put("plannedPlugin", plannedPlugin)
                .put("systemUI", ui).put("editor", app).put("pluginState", loaded)
                .put("aod", feature("support_aod")).put("fullscreen", feature("support_aod_fullscreen"))
                .put("brightness", feature("support_special_localized_aod_brightness"))
                .put("attention", feature("support_aod_aon"))
                .put("on", "1".equals(aodOn) ? Boolean.TRUE :
                        "0".equals(aodOn) || "null".equals(aodOn) ? Boolean.FALSE : JSONObject.NULL);
    }
}
