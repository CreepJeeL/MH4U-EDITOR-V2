package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.ITEM_BOX;
import static com.example.mh4ueditor.core.SaveLayout.ITEM_COUNT;
import static com.example.mh4ueditor.core.SaveLayout.ITEM_SIZE;

/** Item Box: 1.400 slot x (u16 id + u16 jumlah). Bit 11-15 pada word ID tidak dikenal dan selalu dipertahankan. */
public final class Items {
    public static final int MAX_COUNT = 99;
    private static final int ID_MASK = 0x7ff;

    private Items() {}

    private static int off(int slot) {
        if (slot < 0 || slot >= ITEM_COUNT) throw new ValidationException("Slot item di luar rentang (1–" + ITEM_COUNT + ").");
        return ITEM_BOX + slot * ITEM_SIZE;
    }

    public static int id(byte[] p, int slot) { return Bytes.u16(p, off(slot)) & ID_MASK; }

    public static int count(byte[] p, int slot) { return Bytes.u16(p, off(slot) + 2); }

    public static boolean isEmpty(byte[] p, int slot) { return id(p, slot) == 0 && count(p, slot) == 0; }

    /** Slot kosong pertama, atau -1 bila Item Box penuh. */
    public static int firstEmpty(byte[] p) {
        for (int i = 0; i < ITEM_COUNT; i++) if (isEmpty(p, i)) return i;
        return -1;
    }

    public static int usedCount(byte[] p) {
        int n = 0;
        for (int i = 0; i < ITEM_COUNT; i++) if (!isEmpty(p, i)) n++;
        return n;
    }

    /** Atur satu slot. ID harus ada di tabel nama (1..), jumlah 1..99. Gunakan {@link #clear} untuk mengosongkan. */
    public static void set(byte[] p, int slot, int id, int count, NameTables names) {
        int o = off(slot);
        if (id < 1 || id >= names.items.length) {
            throw new ValidationException("ID item harus 1–" + (names.items.length - 1) + " (ID di luar tabel nama bisa merusak save).");
        }
        if (NameTables.isPlaceholderName(names.items[id])) {
            throw new ValidationException("ID item " + id + " adalah placeholder (dummy), bukan item asli di game.");
        }
        if (count < 1 || count > MAX_COUNT) throw new ValidationException("Jumlah harus 1–" + MAX_COUNT + " (gunakan Hapus untuk mengosongkan slot).");
        int high = Bytes.u16(p, o) & ~ID_MASK & 0xffff;
        Bytes.putU16(p, o, high | id);
        Bytes.putU16(p, o + 2, count);
    }

    public static void clear(byte[] p, int slot) {
        int o = off(slot);
        Bytes.putU16(p, o, 0);
        Bytes.putU16(p, o + 2, 0);
    }

    /** Tambah item: bila ID sudah ada, jumlahnya diganti (tanpa slot ganda); bila belum, pakai slot kosong pertama. */
    public static int add(byte[] p, int id, int count, NameTables names) {
        for (int i = 0; i < ITEM_COUNT; i++) {
            if (!isEmpty(p, i) && id(p, i) == id) {
                set(p, i, id, count, names);
                return i;
            }
        }
        int slot = firstEmpty(p);
        if (slot < 0) throw new ValidationException("Item Box penuh (1.400 slot).");
        set(p, slot, id, count, names);
        return slot;
    }

    /** Samakan jumlah semua item yang ada (ID != 0) menjadi {@code count}; mengembalikan banyaknya slot yang berubah. */
    public static int setAllCounts(byte[] p, int count) {
        if (count < 1 || count > MAX_COUNT) throw new ValidationException("Jumlah harus 1–" + MAX_COUNT + ".");
        int changed = 0;
        for (int i = 0; i < ITEM_COUNT; i++) {
            if (id(p, i) == 0) continue;
            if (count(p, i) != count) {
                Bytes.putU16(p, off(i) + 2, count);
                changed++;
            }
        }
        return changed;
    }
}
