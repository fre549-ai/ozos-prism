package com.ozos.prism;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import com.android.apksig.ApkSigner;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Lê as configurações em texto de um APK, grava as alterações e assina de novo. */
final class ApkProject {
    private static final int LIMIT = 200_000;
    private static final Pattern NAME =
            Pattern.compile("(?i)^assets/.*\\.(json|ini|cfg|conf|properties|txt|xml|lua|yaml|yml)$");
    private static final Pattern WORDS =
            Pattern.compile("(?i)fps|frame_?rate|graphic|quality|resolution|shadow");

    final File source;
    final Map<String, String> files = new LinkedHashMap<>();
    final Map<String, String> changes = new LinkedHashMap<>();

    ApkProject(File source) throws IOException {
        this.source = source;
        try (ZipFile zip = new ZipFile(source)) {
            if (zip.getEntry("AndroidManifest.xml") == null) throw new IOException("Não é um APK");
            for (ZipEntry e : Collections.list(zip.entries())) {
                if (files.size() >= 200) break;
                if (!NAME.matcher(e.getName()).matches() || e.getSize() > LIMIT) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    // Só aceita UTF-8 válido, para não corromper arquivos binários ao salvar.
                    String text = StandardCharsets.UTF_8.newDecoder()
                            .decode(ByteBuffer.wrap(read(in))).toString();
                    if (WORDS.matcher(text).find()) files.put(e.getName(), text);
                } catch (CharacterCodingException ignored) {
                    // Arquivo binário.
                }
            }
        }
    }

    String text(String name) {
        return changes.containsKey(name) ? changes.get(name) : files.get(name);
    }

    int unlockFps() {
        int count = 0;
        for (String name : files.keySet()) {
            String before = text(name), after = Rules.unlockFps(before);
            if (!after.equals(before)) {
                changes.put(name, after);
                count++;
            }
        }
        return count;
    }

    File build(File folder) throws Exception {
        File unsigned = new File(folder, "unsigned.apk"), signed = new File(folder, "ozos.apk");
        try (ZipFile zip = new ZipFile(source);
             ZipOutputStream out = new ZipOutputStream(new FileOutputStream(unsigned))) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry old = entries.nextElement();
                byte[] data;
                if (changes.containsKey(old.getName())) {
                    data = changes.get(old.getName()).getBytes(StandardCharsets.UTF_8);
                } else {
                    try (InputStream in = zip.getInputStream(old)) {
                        data = read(in);
                    }
                }
                ZipEntry entry = new ZipEntry(old.getName());
                if (old.getMethod() == ZipEntry.STORED) {
                    CRC32 crc = new CRC32();
                    crc.update(data);
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(data.length);
                    entry.setCrc(crc.getValue());
                }
                out.putNextEntry(entry);
                out.write(data);
                out.closeEntry();
            }
        }
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias("ozos")) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder("ozos", KeyProperties.PURPOSE_SIGN)
                    .setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .build());
            generator.generateKeyPair();
        }
        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder("ozos",
                (PrivateKey) store.getKey("ozos", null),
                Collections.singletonList((X509Certificate) store.getCertificate("ozos"))).build();
        new ApkSigner.Builder(Collections.singletonList(signer))
                .setInputApk(unsigned)
                .setOutputApk(signed)
                .setV1SigningEnabled(false)
                .setV2SigningEnabled(true)
                .setMinSdkVersion(26)
                .build()
                .sign();
        unsigned.delete();
        return signed;
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[65536];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
    }

    private static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        copy(in, out);
        return out.toByteArray();
    }
}
