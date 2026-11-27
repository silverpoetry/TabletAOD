package com.silverpoetry.tabletAOD.install;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.os.Build;
import android.system.Os;
import com.android.apksig.ApkVerifier;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;

final class EditorFiles {
    static final String PACKAGE = "com.miui.aod";
    static final String ACTION = "com.android.systemui.action.PLUGIN_DOZE";
    private static final File DOWNLOAD = new File("/sdcard/Download");
    final Path module, saved, target;
    final PackageManager pm;

    EditorFiles(Path module, PackageManager pm) throws IOException {
        this.module = module;
        this.pm = pm;
        saved = module.resolve("private/editor.apk");
        String relative = Manager.read(module.resolve("aod-path")).trim();
        target = relative.isEmpty() ? null : module.resolve(relative);
    }

    boolean enabled() { return target != null && Files.isRegularFile(target); }
    Path selected() { return enabled() ? target : saved; }

    PackageInfo info(Path file) {
        return Files.isRegularFile(file) ? pm.getPackageArchiveInfo(file.toString(), 0) : null;
    }

    private List<File> candidates() {
        File[] files = DOWNLOAD.listFiles(f -> f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".apk"));
        List<File> result = new ArrayList<>();
        if (files == null) return result;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File file : files) {
            PackageInfo info = info(file.toPath());
            if (info != null && PACKAGE.equals(info.packageName)) result.add(file);
        }
        return result;
    }

    JSONArray choices() throws Exception {
        JSONArray result = new JSONArray();
        for (File file : candidates()) result.put(file.getName());
        return result;
    }

    void select(String encodedName) throws Exception {
        byte[] bytes = new byte[encodedName.length() / 2];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) Integer.parseInt(encodedName.substring(i * 2, i * 2 + 2), 16);
        File file = new File(DOWNLOAD, new String(bytes, StandardCharsets.UTF_8)).getCanonicalFile();
        if (!DOWNLOAD.getCanonicalFile().equals(file.getParentFile())) throw new IOException("请在 Download 中选择 APK。");
        importFile(file.toPath(), selected());
    }

    void setup(boolean load, Path previous) throws Exception {
        Path bundled = module.resolve("aod.apk");
        Path source = null;
        if (!load && Files.isRegularFile(bundled)) {
            // Keep the optional payload for the dashboard, and check it only if the user mounts it.
            Files.move(bundled, saved, StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        if (Files.isRegularFile(bundled)) source = bundled;
        else if (load) {
            File named = new File(DOWNLOAD, "MIUIAod.apk");
            if (named.isFile()) source = named.toPath();
            else {
                List<File> files = candidates();
                if (files.size() > 1) throw new IOException("Download 中有多个锁屏编辑，请将要用的命名为 MIUIAod.apk。");
                if (files.size() == 1) source = files.get(0).toPath();
            }
        }
        if (source == null && Files.isRegularFile(previous.resolve("control.sh"))) {
            Path prior = new EditorFiles(previous, pm).selected();
            if (Files.isRegularFile(prior)) source = prior;
        }
        if (source != null) importFile(source, load ? mountTarget() : saved);
        else if (load) throw new IOException("Download 中没有手机版「息屏与锁屏编辑」APK。");
    }

    private Path mountTarget() throws IOException {
        if (target == null) throw new IOException("找不到系统锁屏编辑的挂载位置。");
        return target;
    }

    void setEnabled(boolean on) throws Exception {
        if (on == enabled()) return;
        Path from = selected();
        if (!Files.isRegularFile(from)) throw new IOException("请先选择锁屏编辑 APK。");
        Path to = on ? mountTarget() : saved;
        Files.createDirectories(to.getParent());
        if (on) {
            validate(from);
            prepareMount(from);
        }
        Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
    }

    // Verify the private copy, then publish it with one rename. Downloads can change while being read.
    private void importFile(Path from, Path to) throws Exception {
        Files.createDirectories(to.getParent());
        Path temp = Files.createTempFile(to.getParent(), ".editor-", ".apk");
        try {
            Files.copy(from, temp, StandardCopyOption.REPLACE_EXISTING);
            validate(temp);
            if (to.equals(target)) prepareMount(temp);
            else Os.chmod(temp.toString(), 0600);
            Files.move(temp, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void prepareMount(Path file) throws Exception {
        String stock = "/" + module.relativize(target);
        Os.chmod(file.toString(), 0644);
        Os.setxattr(file.toString(), "security.selinux", Os.getxattr(stock, "security.selinux"), 0);
    }

    private void validate(Path file) throws Exception {
        PackageInfo info = info(file);
        if (info == null || !PACKAGE.equals(info.packageName)) throw new IOException("所选 APK 不是小米「息屏与锁屏编辑」。");
        ApkVerifier.Result checked = new ApkVerifier.Builder(file.toFile())
                .setMinCheckedPlatformVersion(Build.VERSION.SDK_INT).setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT)
                .build().verify();
        Set<Signature> signers = new HashSet<>();
        for (X509Certificate cert : checked.getSignerCertificates()) signers.add(new Signature(cert.getEncoded()));
        PackageInfo installed = pm.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES);
        Set<Signature> current = new HashSet<>(Arrays.asList(installed.signingInfo.getApkContentsSigners()));
        boolean compatible = signers.equals(current);
        if (!compatible && signers.size() == 1 && !installed.signingInfo.hasMultipleSigners())
            compatible = pm.hasSigningCertificate(PACKAGE, signers.iterator().next().toByteArray(), PackageManager.CERT_INPUT_RAW_X509);
        if (!checked.isVerified() || !compatible) throw new IOException("APK 签名与系统锁屏编辑不匹配。");
        if (!hasRenderer(info, file)) throw new IOException("这份锁屏编辑缺少息屏渲染服务。");
    }

    private boolean hasRenderer(PackageInfo info, Path file) throws Exception {
        info.applicationInfo.sourceDir = info.applicationInfo.publicSourceDir = file.toString();
        Resources res = pm.getResourcesForApplication(info.applicationInfo);
        try (XmlResourceParser xml = res.getAssets().openXmlResourceParser("AndroidManifest.xml")) {
            int service = -1;
            for (int event = xml.next(); event != XmlResourceParser.END_DOCUMENT; event = xml.next()) {
                if (event == XmlResourceParser.END_TAG && xml.getDepth() == service) service = -1;
                if (event != XmlResourceParser.START_TAG) continue;
                if ("service".equals(xml.getName())) service = xml.getDepth();
                if (service >= 0 && "action".equals(xml.getName()) && ACTION.equals(
                        xml.getAttributeValue("http://schemas.android.com/apk/res/android", "name"))) return true;
            }
        }
        return false;
    }
}
