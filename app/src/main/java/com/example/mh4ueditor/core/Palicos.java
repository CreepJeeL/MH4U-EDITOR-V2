package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.PALICO_COUNT;
import static com.example.mh4ueditor.core.SaveLayout.PALICO_MAIN;
import static com.example.mh4ueditor.core.SaveLayout.PALICO_SIZE;
import static com.example.mh4ueditor.core.SaveLayout.PALICO_TEAM;

/**
 * Palico: 56 rekaman x 232 byte (0 = utama, 1..5 = tim, 6..55 = cadangan; penamaan mengikuti mh4edit).
 * Hanya nama (byte 0..23, UTF-16LE, maks 12 karakter) dan EXP (u64 di 0x70) yang diedit; byte lain dipertahankan.
 * Struktur rekaman berbeda-beda (mis. Palico hasil unduhan menyimpan nama pembuat), jadi tidak ada field lain yang disentuh.
 */
public final class Palicos {
    public static final int NAME_BYTES = 24;
    public static final int NAME_MAX_CHARS = 12;
    public static final int EXP_OFFSET = 0x70;
    /**
     * Batas atas EXP untuk pengeditan. BUKAN aturan game yang diketahui: batas resmi tidak tersedia, jadi ini nilai
     * konservatif pilihan saya agar nilai absurd tidak tertulis. Boleh dinaikkan bila ada data resmi.
     */
    public static final long EXP_MAX_EDIT = 9999999L;

    private Palicos() {}

    static int off(int i) {
        if (i < 0 || i >= PALICO_COUNT) throw new ValidationException("Indeks Palico di luar rentang.");
        return i == 0 ? PALICO_MAIN : PALICO_TEAM + (i - 1) * PALICO_SIZE;
    }

    public static String label(int i) {
        if (i == 0) return "Utama";
        if (i <= 5) return "Tim #" + i;
        return "Cadangan #" + (i - 5);
    }

    public static String name(byte[] p, int i) { return Bytes.readName(p, off(i), NAME_BYTES); }

    public static long exp(byte[] p, int i) { return Bytes.u64(p, off(i) + EXP_OFFSET); }

    /**
     * Palico asli: bernama dan punya data di luar blok nama. Rekaman yang hanya berisi sisa flag (mis. beberapa slot
     * cadangan kosong) tidak dianggap Palico dan tidak boleh diedit.
     */
    public static boolean isReal(byte[] p, int i) {
        int o = off(i);
        if (name(p, i).length() == 0) return false;
        return !Bytes.allZero(p, o + NAME_BYTES, PALICO_SIZE - NAME_BYTES);
    }

    public static int realCount(byte[] p) {
        int n = 0;
        for (int i = 0; i < PALICO_COUNT; i++) if (isReal(p, i)) n++;
        return n;
    }

    /** Ubah nama dan/atau EXP. Hanya field yang benar-benar berubah yang ditulis. */
    public static void set(byte[] p, int i, String newName, long newExp) {
        if (!isReal(p, i)) throw new ValidationException("Slot Palico ini kosong atau berisi data tidak biasa; tidak diedit demi keamanan.");
        int o = off(i);
        boolean nameChanged = !name(p, i).equals(newName);
        boolean expChanged = exp(p, i) != newExp;
        if (nameChanged) {
            String problem = Bytes.nameProblem(newName, NAME_MAX_CHARS, false);
            if (problem != null) throw new ValidationException(problem);
        }
        if (expChanged && (newExp < 0 || newExp > EXP_MAX_EDIT)) {
            throw new ValidationException("EXP harus 0–" + EXP_MAX_EDIT + ".");
        }
        if (nameChanged) Bytes.writeName(p, o, NAME_BYTES, newName);
        if (expChanged) Bytes.putU64(p, o + EXP_OFFSET, newExp);
    }
}
