package com.example.mh4ueditor.core;

import java.nio.charset.Charset;

/** Helper little-endian untuk buffer byte. Hanya memakai API yang tersedia di Android API 26. */
final class Bytes {
    private static final Charset UTF16LE = Charset.forName("UTF-16LE");

    private Bytes() {}

    static int u8(byte[] d, int o) { return d[o] & 0xff; }

    static int u16(byte[] d, int o) { return (d[o] & 0xff) | ((d[o + 1] & 0xff) << 8); }

    static long u32(byte[] d, int o) { return ((long) u16(d, o)) | (((long) u16(d, o + 2)) << 16); }

    static long u64(byte[] d, int o) { return u32(d, o) | (u32(d, o + 4) << 32); }

    static void putU8(byte[] d, int o, int v) { d[o] = (byte) v; }

    static void putU16(byte[] d, int o, int v) { d[o] = (byte) v; d[o + 1] = (byte) (v >>> 8); }

    static void putU64(byte[] d, int o, long v) {
        for (int i = 0; i < 8; i++) d[o + i] = (byte) (v >>> (8 * i));
    }

    static boolean allZero(byte[] d, int o, int len) {
        for (int i = 0; i < len; i++) if (d[o + i] != 0) return false;
        return true;
    }

    /** Baca string UTF-16LE sepanjang maksimal {@code bytes} byte, berhenti di NUL pertama (sama seperti mh4edit). */
    static String readName(byte[] d, int o, int bytes) {
        int end = 0;
        while (end + 1 < bytes && (d[o + end] != 0 || d[o + end + 1] != 0)) end += 2;
        return new String(d, o, end, UTF16LE);
    }

    /** Isi {@code bytes} byte dengan 0 lalu tulis nama UTF-16LE (sama seperti Serialize() di mh4edit). */
    static void writeName(byte[] d, int o, int bytes, String name) {
        byte[] enc = name.getBytes(UTF16LE);
        if (enc.length > bytes) throw new IllegalArgumentException("Nama terlalu panjang");
        for (int i = 0; i < bytes; i++) d[o + i] = 0;
        System.arraycopy(enc, 0, d, o, enc.length);
    }

    /** Nama valid: 1..maxChars karakter BMP, tanpa karakter kontrol/NUL/surrogate. Mengembalikan pesan galat atau null. */
    static String nameProblem(String name, int maxChars, boolean allowEmpty) {
        if (name == null) return "Nama kosong.";
        if (name.length() == 0) return allowEmpty ? null : "Nama tidak boleh kosong.";
        if (name.length() > maxChars) return "Nama maksimal " + maxChars + " karakter.";
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < 0x20 || c == 0x7f || (c >= 0x80 && c < 0xa0)) return "Nama mengandung karakter kontrol.";
            if (Character.isSurrogate(c)) return "Karakter di luar BMP (mis. emoji) tidak didukung pada nama.";
        }
        return null;
    }
}
