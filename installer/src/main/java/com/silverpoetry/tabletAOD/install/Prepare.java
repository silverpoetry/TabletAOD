package com.silverpoetry.tabletAOD.install;

import com.android.apksig.ApkSigner;
import com.android.apksig.KeyConfig;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.security.auth.x500.X500Principal;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

public final class Prepare {
    private static final String KEY_ALIAS = "framework-overlay";
    private static final char[] KEY_PASSWORD = "local-overlay".toCharArray();

    public static void main(String[] args) throws Exception {
        File features = new File(args[0]);
        File overlay = new File(args[1]);
        Path product = new File(args[2]).toPath();
        Path keys = new File(args[3]).toPath();

        Path featureDirectory = Files.createDirectories(product.resolve("etc/device_features"));
        writeFeatures(features, featureDirectory.resolve(features.getName()).toFile(), "1".equals(args[4]));
        if (overlay.isFile()) {
            Path overlayDirectory = Files.createDirectories(product.resolve("overlay"));
            patchOverlay(overlay, overlayDirectory.resolve(overlay.getName()).toFile(), keys);
        }
    }

    private static void writeFeatures(File source, File output, boolean attention) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setExpandEntityReferences(false);
        Document xml = factory.newDocumentBuilder().parse(source);
        Element root = xml.getDocumentElement();
        enableFeature(xml, root, "support_aod");
        enableFeature(xml, root, "support_aod_fullscreen");
        enableFeature(xml, root, "inner_screen_support_aod_fullscreen");
        enableFeature(xml, root, "support_special_localized_aod_brightness");
        if (attention) enableFeature(xml, root, "support_aod_aon");
        TransformerFactory.newInstance().newTransformer().transform(new DOMSource(xml), new StreamResult(output));
    }

    private static void enableFeature(Document xml, Element root, String name) {
        boolean present = false;
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element && "bool".equals(node.getNodeName())
                    && name.equals(((Element) node).getAttribute("name"))) {
                node.setTextContent("true");
                present = true;
            }
        }
        if (!present) {
            Element feature = xml.createElement("bool");
            feature.setAttribute("name", name);
            feature.setTextContent("true");
            root.appendChild(xml.createTextNode("    "));
            root.appendChild(feature);
            root.appendChild(xml.createTextNode("\n"));
        }
    }

    private static void patchOverlay(File source, File output, Path keys) throws Exception {
        File unsigned = File.createTempFile("overlay-unsigned-", ".apk", output.getParentFile());
        try {
            try (ZipFile original = new ZipFile(source)) {
                byte[] resources = readEntry(original, original.getEntry("resources.arsc"));
                byte[] patched = OverlayResources.enableAod(resources);
                if (Arrays.equals(resources, patched)) {
                    Files.copy(source.toPath(), output.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    return;
                }
                try (ZipOutputStream archive = new ZipOutputStream(Files.newOutputStream(unsigned.toPath()))) {
                    // Store resources first so its 44-byte local ZIP header leaves it word aligned.
                    writeEntry(archive, "resources.arsc", patched, ZipEntry.STORED);
                    Enumeration<? extends ZipEntry> entries = original.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (entry.isDirectory() || "resources.arsc".equals(name) || isSignature(name)) continue;
                        writeEntry(archive, name, readEntry(original, entry), ZipEntry.DEFLATED);
                    }
                }
            }
            KeyStore signingKeys = signingKeys(keys);
            PrivateKey privateKey = (PrivateKey) signingKeys.getKey(KEY_ALIAS, KEY_PASSWORD);
            X509Certificate certificate = (X509Certificate) signingKeys.getCertificate(KEY_ALIAS);
            ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder("LCD-AOD", new KeyConfig.Jca(privateKey),
                    Collections.singletonList(certificate)).build();
            new ApkSigner.Builder(Collections.singletonList(signer)).setInputApk(unsigned).setOutputApk(output)
                    .setMinSdkVersion(28).setV1SigningEnabled(false).setV2SigningEnabled(true)
                    .setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
        } finally {
            Files.deleteIfExists(unsigned.toPath());
        }
    }

    private static boolean isSignature(String name) {
        if (!name.startsWith("META-INF/")) return false;
        String upper = name.toUpperCase(Locale.ROOT);
        return upper.equals("META-INF/MANIFEST.MF") || upper.endsWith(".SF")
                || upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC");
    }

    private static byte[] readEntry(ZipFile file, ZipEntry entry) throws IOException {
        if (entry == null) throw new IOException("Missing stock overlay resources.arsc");
        try (InputStream input = file.getInputStream(entry)) {
            ByteArrayOutputStream content = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int size; (size = input.read(buffer)) != -1;) content.write(buffer, 0, size);
            return content.toByteArray();
        }
    }

    private static void writeEntry(ZipOutputStream archive, String name, byte[] contents, int method)
            throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(1230768000000L);
        entry.setMethod(method);
        if (method == ZipEntry.STORED) {
            CRC32 crc = new CRC32();
            crc.update(contents);
            entry.setSize(contents.length);
            entry.setCrc(crc.getValue());
        }
        archive.putNextEntry(entry);
        archive.write(contents);
        archive.closeEntry();
    }

    private static KeyStore signingKeys(Path path) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        if (Files.exists(path)) {
            try (InputStream input = Files.newInputStream(path)) {
                store.load(input, KEY_PASSWORD);
            }
            return store;
        }
        store.load(null, KEY_PASSWORD);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        store.setKeyEntry(KEY_ALIAS, keys.getPrivate(), KEY_PASSWORD, new Certificate[]{selfSign(keys)});
        Path temporary = Files.createTempFile(path.getParent(), "overlay-key-", ".p12");
        try {
            try (java.io.OutputStream output = Files.newOutputStream(temporary)) {
                store.store(output, KEY_PASSWORD);
            }
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return store;
    }

    private static X509Certificate selfSign(KeyPair keys) throws Exception {
        // sha256WithRSAEncryption AlgorithmIdentifier.
        byte[] algorithm = {0x30, 0x0d, 0x06, 0x09, 0x2a, (byte) 0x86, 0x48,
                (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x0b, 0x05, 0x00};
        byte[] name = new X500Principal("CN=HyperOS LCD AOD resource overlay").getEncoded();
        byte[] validity = der(0x30, der(0x17, "200101000000Z".getBytes(StandardCharsets.US_ASCII)),
                der(0x17, "491231235959Z".getBytes(StandardCharsets.US_ASCII)));
        byte[] serial = new BigInteger(120, new SecureRandom()).add(BigInteger.ONE).toByteArray();
        byte[] tbs = der(0x30, der(0xa0, der(0x02, new byte[]{2})), der(0x02, serial),
                algorithm, name, validity, name, keys.getPublic().getEncoded());
        java.security.Signature signature = java.security.Signature.getInstance("SHA256withRSA");
        signature.initSign(keys.getPrivate());
        signature.update(tbs);
        byte[] signed = der(0x30, tbs, algorithm, der(0x03, new byte[]{0}, signature.sign()));
        return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(signed));
    }

    private static byte[] der(int tag, byte[]... parts) throws IOException {
        int length = 0;
        for (byte[] part : parts) length += part.length;
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        encoded.write(tag);
        if (length < 128) encoded.write(length);
        else if (length < 256) {
            encoded.write(0x81);
            encoded.write(length);
        } else {
            encoded.write(0x82);
            encoded.write(length >>> 8);
            encoded.write(length);
        }
        for (byte[] part : parts) encoded.write(part);
        return encoded.toByteArray();
    }
}
