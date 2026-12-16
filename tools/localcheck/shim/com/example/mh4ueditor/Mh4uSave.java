package com.example.mh4ueditor;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/** SHIM LOKAL (bukan bagian repo): port Java 1:1 dari Mh4uSave.kt agar tes bisa jalan tanpa kompiler Kotlin. */
public final class Mh4uSave {
    public static final int SAVE_SIZE = 81408;
    private static final byte[] KEY = "blowfish key iorajegqmrna4itjeangmb agmwgtobjteowhv9mope".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private final byte[] plain;
    private final int saveKey;

    private Mh4uSave(byte[] plain, int saveKey) { this.plain = plain; this.saveKey = saveKey; }

    public int getSaveKey() { return saveKey; }
    public byte[] plainBytes() { return plain.clone(); }
    public byte[] buffer() { return plain; }

    public byte[] encryptVerified() {
        byte[] out = encrypt();
        if (out.length != SAVE_SIZE) throw new IllegalStateException("Ukuran hasil enkripsi salah (" + out.length + " byte).");
        Mh4uSave reopened = decrypt(out);
        if (reopened.saveKey != saveKey) throw new IllegalStateException("Save key hasil enkripsi tidak cocok.");
        if (!Arrays.equals(reopened.plainBytes(), finalizedPlain())) throw new IllegalStateException("Verifikasi ulang gagal: data hasil dekripsi berbeda dari data yang diedit.");
        return out;
    }

    private byte[] finalizedPlain() {
        byte[] out = plain.clone();
        long checksum = 0L;
        for (int i = 8; i < out.length; i++) checksum = (checksum + (out[i] & 0xff)) & 0xffffffffL;
        putU16(out, 0, 16);
        putU16(out, 2, saveKey);
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(4, (int) checksum);
        return out;
    }

    public byte[] encrypt() {
        byte[] out = plain.clone();
        long checksum = 0L;
        for (int i = 8; i < out.length; i++) checksum = (checksum + (out[i] & 0xff)) & 0xffffffffL;
        putU16(out, 0, 16);
        putU16(out, 2, saveKey);
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(4, (int) checksum);
        xorSaveKey(out, saveKey);
        reverseWords(out);
        blowfish(out, Cipher.ENCRYPT_MODE);
        reverseWords(out);
        return out;
    }

    public static Mh4uSave decrypt(byte[] encrypted) {
        if (encrypted.length != SAVE_SIZE) throw new IllegalArgumentException("Ukuran user1 harus " + SAVE_SIZE + " byte; file ini " + encrypted.length + " byte.");
        byte[] data = encrypted.clone();
        reverseWords(data);
        blowfish(data, Cipher.DECRYPT_MODE);
        reverseWords(data);
        int magic = u16(data, 0);
        if (magic != 16) throw new IllegalArgumentException("Header save tidak cocok (magic=" + magic + "). Pastikan yang dipilih adalah file user1 MH4U terenkripsi.");
        int key = u16(data, 2);
        xorSaveKey(data, key);
        long stored = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt(4) & 0xffffffffL;
        long calculated = 0L;
        for (int i = 8; i < data.length; i++) calculated = (calculated + (data[i] & 0xff)) & 0xffffffffL;
        if (stored != calculated) throw new IllegalArgumentException("Checksum tidak cocok. File mungkin rusak atau bukan save MH4U yang didukung.");
        return new Mh4uSave(data, key);
    }

    public static Mh4uSave fromPlain(byte[] plain, int key) {
        if (plain.length != SAVE_SIZE) throw new IllegalArgumentException("Ukuran data harus " + SAVE_SIZE + " byte.");
        if (key < 0 || key > 0xffff) throw new IllegalArgumentException("Save key di luar rentang.");
        return new Mh4uSave(plain.clone(), key);
    }

    private static void blowfish(byte[] data, int mode) {
        try {
            Cipher cipher = Cipher.getInstance("Blowfish/ECB/NoPadding");
            cipher.init(mode, new SecretKeySpec(KEY, "Blowfish"));
            byte[] result = cipher.doFinal(data);
            System.arraycopy(result, 0, data, 0, data.length);
        } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private static void reverseWords(byte[] data) {
        for (int i = 0; i < data.length; i += 4) {
            byte t = data[i]; data[i] = data[i + 3]; data[i + 3] = t;
            t = data[i + 1]; data[i + 1] = data[i + 2]; data[i + 2] = t;
        }
    }

    private static void xorSaveKey(byte[] data, int originalKey) {
        int key = originalKey;
        int i = 4;
        while (i < data.length) {
            if (key == 0) key = 1;
            key = (key * 0xb0) % 0xff53;
            int value = ((data[i] & 0xff) | ((data[i + 1] & 0xff) << 8)) ^ key;
            data[i] = (byte) value;
            data[i + 1] = (byte) (value >>> 8);
            i += 2;
        }
    }

    private static int u16(byte[] d, int o) { return (d[o] & 0xff) | ((d[o + 1] & 0xff) << 8); }
    private static void putU16(byte[] d, int o, int v) { d[o] = (byte) v; d[o + 1] = (byte) (v >>> 8); }
}
