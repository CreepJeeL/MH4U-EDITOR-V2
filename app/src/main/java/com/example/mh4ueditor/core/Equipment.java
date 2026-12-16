package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.EQUIPPED_COPY;
import static com.example.mh4ueditor.core.SaveLayout.EQUIPPED_COUNT;
import static com.example.mh4ueditor.core.SaveLayout.EQUIPPED_INDEX;
import static com.example.mh4ueditor.core.SaveLayout.EQUIP_BOX;
import static com.example.mh4ueditor.core.SaveLayout.EQUIP_COUNT;
import static com.example.mh4ueditor.core.SaveLayout.EQUIP_SIZE;

/**
 * Equipment Box: 1.400 rekaman x 28 byte. Rekaman diedit dengan patch byte mentah sehingga byte yang tidak dikenal
 * (mis. byte 4-5 armor) selalu dipertahankan. Rekaman yang sedang dipakai juga disalin di EQUIPPED_COPY dan
 * harus tetap sinkron (sama seperti SerializeCharacterEquip di mh4edit).
 *
 * Tata letak rekaman: [0]=tipe, [1]=byte tipe-spesifik (numSlots talisman), [2..3]=id, [6/8/10]=jewel slot 1-3
 * (bit 15 = fixed), Talisman: [0xC]=skill1 id, [0xE]=skill1 poin, [0x10]=skill2 id, [0x12]=skill2 poin.
 * Relic menyimpan statistik di byte 4-5 dan 0xC-0x13; relic TIDAK diedit (tabel statistiknya tidak tersedia).
 */
public final class Equipment {
    public static final int TYPE_TALISMAN = 6;
    public static final int MAX_TALISMAN_SLOTS = 3;
    public static final int MAX_SKILL_POINTS = 20;
    private static final int SLOT_OFFSET = 6;
    private static final int FIXED_FLAG = 0x8000;
    private static final int JEWEL_MASK = 0x7fff;
    public static final int NO_INDEX = 0xffff;

    private Equipment() {}

    public static boolean isArmorType(int t) { return t >= 1 && t <= 5; }

    public static boolean isWeaponType(int t) { return t >= 7 && t <= 20; }

    public static boolean isTalismanType(int t) { return t == TYPE_TALISMAN; }

    static int off(int i) {
        if (i < 0 || i >= EQUIP_COUNT) throw new ValidationException("Slot equipment di luar rentang (1–" + EQUIP_COUNT + ").");
        return EQUIP_BOX + i * EQUIP_SIZE;
    }

    public static int type(byte[] p, int i) { return Bytes.u8(p, off(i)); }

    public static int id(byte[] p, int i) { return Bytes.u16(p, off(i) + 2); }

    public static boolean isEmpty(byte[] p, int i) { return type(p, i) == 0; }

    public static int usedCount(byte[] p) {
        int n = 0;
        for (int i = 0; i < EQUIP_COUNT; i++) if (!isEmpty(p, i)) n++;
        return n;
    }

    public static int firstEmpty(byte[] p) {
        for (int i = 0; i < EQUIP_COUNT; i++) if (isEmpty(p, i)) return i;
        return -1;
    }

    public static int lastUsed(byte[] p) {
        for (int i = EQUIP_COUNT - 1; i >= 0; i--) if (!isEmpty(p, i)) return i;
        return -1;
    }

    /** Indeks perlengkapan terpasang (0=senjata,1=chest,2=arms,3=waist,4=legs,5=head,6=talisman) -> indeks box. */
    public static int equippedIndex(byte[] p, int k) { return Bytes.u16(p, EQUIPPED_INDEX + 2 * k); }

    /** Posisi pakai (0..6) bila rekaman i sedang dipakai, selain itu -1. */
    public static int equippedSlot(byte[] p, int i) {
        for (int k = 0; k < EQUIPPED_COUNT; k++) if (equippedIndex(p, k) == i) return k;
        return -1;
    }

    private static boolean fitsEquipped(int k, int type) {
        return k == 0 ? isWeaponType(type) : type == k;
    }

    /** Alasan rekaman tidak boleh diubah (relic, ID tak dikenal, dst.), atau null bila boleh diedit. */
    public static String lockReason(byte[] p, int i, NameTables names) {
        int t = type(p, i);
        if (t == 0) return null;
        if (t < 1 || t > 20) return "Tipe equipment tidak dikenal (" + t + ").";
        int id = id(p, i);
        String[] table = names.equipNames(t);
        if (id >= table.length) return "ID " + id + " tidak ada di tabel nama; data tidak diubah demi keamanan.";
        if (NameTables.isPlaceholderName(table[id])) {
            return "ID " + id + " berstatus placeholder (dummy) pada tabel nama, kemungkinan tabel meleset di sini; data tidak diubah demi keamanan.";
        }
        int o = off(i);
        if (isWeaponType(t) && NameTables.isRelicName(table[id])) {
            return "Senjata relic/kustom: statistiknya belum bisa diedit dengan aman.";
        }
        if (isArmorType(t) && (Bytes.u8(p, o + 0x0C) != 0 || Bytes.u8(p, o + 0x0D) != 0 || Bytes.u8(p, o + 0x10) != 0
                || Bytes.u8(p, o + 0x11) != 0 || Bytes.u8(p, o + 0x12) != 0)) {
            return "Armor relic/kustom: statistiknya belum bisa diedit dengan aman.";
        }
        return null;
    }

    public static EquipDraft read(byte[] p, int i) {
        int o = off(i);
        EquipDraft d = new EquipDraft();
        d.type = Bytes.u8(p, o);
        d.id = Bytes.u16(p, o + 2);
        for (int s = 0; s < 3; s++) d.slots[s] = Bytes.u16(p, o + SLOT_OFFSET + 2 * s) & JEWEL_MASK;
        if (d.type == TYPE_TALISMAN) {
            d.numSlots = Bytes.u8(p, o + 1);
            d.skill1Id = Bytes.u16(p, o + 0x0C);
            d.skill1Amount = Bytes.u16(p, o + 0x0E);
            d.skill2Id = Bytes.u16(p, o + 0x10);
            d.skill2Amount = Bytes.u16(p, o + 0x12);
        }
        return d;
    }

    private static boolean differs(int a, int b) { return a != b; }

    /**
     * Validasi draf. Pada rekaman yang sudah ada, hanya field yang DIUBAH yang diperiksa terhadap batas tabel;
     * nilai lama yang tidak biasa tidak boleh menghalangi pengeditan field lain (dan tetap dipertahankan).
     */
    private static void validateDraft(byte[] p, int i, EquipDraft d, NameTables names, boolean isNew) {
        EquipDraft cur = isNew ? null : read(p, i);
        if (d.type < 1 || d.type > 20) throw new ValidationException("Pilih jenis equipment yang valid.");
        String[] table = names.equipNames(d.type);
        boolean sameKey = cur != null && cur.type == d.type && cur.id == d.id;
        if (!sameKey) {
            if (d.id < 1 || d.id >= table.length) {
                throw new ValidationException("ID " + NameTables.typeName(d.type) + " harus 1–" + (table.length - 1) + ".");
            }
            if (NameTables.isPlaceholderName(table[d.id])) {
                throw new ValidationException("ID " + d.id + " (" + NameTables.typeName(d.type) + ") adalah placeholder (dummy), bukan equipment asli di game.");
            }
            if (isWeaponType(d.type) && NameTables.isRelicName(table[d.id])) {
                throw new ValidationException("\"" + table[d.id] + "\" adalah senjata relic; statistik relic belum didukung sehingga tidak dibuat/diubah.");
            }
        }
        if (!isNew) {
            String lock = lockReason(p, i, names);
            if (lock != null) throw new ValidationException(lock);
            int k = equippedSlot(p, i);
            if (k >= 0 && !fitsEquipped(k, d.type)) {
                throw new ValidationException("Equipment ini sedang dipakai di posisi " + equippedLabel(k) + "; jenisnya harus tetap dalam kategori yang sama.");
            }
        }
        for (int s = 0; s < 3; s++) {
            boolean changed = cur == null || !sameKey || differs(cur.slots[s], d.slots[s]);
            if (changed && (d.slots[s] < 0 || d.slots[s] >= names.jewels.length)) {
                throw new ValidationException("Jewel slot " + (s + 1) + " harus 0–" + (names.jewels.length - 1) + ".");
            }
        }
        if (d.type == TYPE_TALISMAN) validateTalisman(cur != null && sameKey ? cur : null, d, names);
    }

    private static void validateTalisman(EquipDraft cur, EquipDraft d, NameTables names) {
        boolean fresh = cur == null;
        if ((fresh || differs(cur.numSlots, d.numSlots)) && (d.numSlots < 0 || d.numSlots > MAX_TALISMAN_SLOTS)) {
            throw new ValidationException("Jumlah slot talisman harus 0–" + MAX_TALISMAN_SLOTS + ".");
        }
        if (fresh || differs(cur.numSlots, d.numSlots) || differsSlots(cur, d)) {
            for (int s = Math.max(0, Math.min(3, d.numSlots)); s < 3; s++) {
                if (d.slots[s] != 0) throw new ValidationException("Jewel slot " + (s + 1) + " harus kosong karena talisman hanya punya " + d.numSlots + " slot.");
            }
        }
        boolean s1 = fresh || differs(cur.skill1Id, d.skill1Id) || differs(cur.skill1Amount, d.skill1Amount);
        boolean s2 = fresh || differs(cur.skill2Id, d.skill2Id) || differs(cur.skill2Amount, d.skill2Amount);
        if (s1) checkSkill(d.skill1Id, d.skill1Amount, names);
        if (s2) checkSkill(d.skill2Id, d.skill2Amount, names);
    }

    private static boolean differsSlots(EquipDraft a, EquipDraft b) {
        for (int s = 0; s < 3; s++) if (a.slots[s] != b.slots[s]) return true;
        return false;
    }

    private static void checkSkill(int id, int amount, NameTables names) {
        if (id < 0 || id >= names.skills.length) throw new ValidationException("ID skill harus 0–" + (names.skills.length - 1) + ".");
        if (amount < 0 || amount > MAX_SKILL_POINTS) throw new ValidationException("Poin skill harus 0–" + MAX_SKILL_POINTS + ".");
        if ((id == 0) != (amount == 0)) throw new ValidationException("Skill kosong harus berpoin 0, dan skill terisi harus berpoin > 0.");
    }

    /** Tulis draf ke rekaman i (ubah rekaman yang ada). Semua validasi dijalankan sebelum ada byte yang berubah. */
    public static void write(byte[] p, int i, EquipDraft d, NameTables names) {
        if (isEmpty(p, i)) throw new ValidationException("Slot ini kosong; gunakan Tambah untuk membuat equipment baru.");
        validateDraft(p, i, d, names, false);
        store(p, i, d);
    }

    /** Buat equipment baru di slot kosong pertama dan kembalikan indeksnya. */
    public static int add(byte[] p, EquipDraft d, NameTables names) {
        int slot = -1;
        for (int i = 0; i < EQUIP_COUNT && slot < 0; i++) {
            if (isEmpty(p, i) && equippedSlot(p, i) < 0) slot = i;
        }
        if (slot < 0) throw new ValidationException("Equipment Box penuh (1.400 slot).");
        validateDraft(p, slot, d, names, true);
        store(p, slot, d);
        return slot;
    }

    private static void store(byte[] p, int i, EquipDraft d) {
        int o = off(i);
        boolean sameRecord = Bytes.u8(p, o) == d.type && Bytes.u16(p, o + 2) == d.id;
        byte[] rec = new byte[EQUIP_SIZE];
        if (sameRecord) System.arraycopy(p, o, rec, 0, EQUIP_SIZE); // pertahankan byte yang tidak dikenal
        Bytes.putU8(rec, 0, d.type);
        Bytes.putU16(rec, 2, d.id);
        for (int s = 0; s < 3; s++) {
            int po = SLOT_OFFSET + 2 * s;
            int flag = sameRecord ? (Bytes.u16(rec, po) & FIXED_FLAG) : 0;
            Bytes.putU16(rec, po, flag | d.slots[s]);
        }
        if (d.type == TYPE_TALISMAN) {
            Bytes.putU8(rec, 1, d.numSlots);
            Bytes.putU16(rec, 0x0C, d.skill1Id);
            Bytes.putU16(rec, 0x0E, d.skill1Amount);
            Bytes.putU16(rec, 0x10, d.skill2Id);
            Bytes.putU16(rec, 0x12, d.skill2Amount);
        }
        System.arraycopy(rec, 0, p, o, EQUIP_SIZE);
        int k = equippedSlot(p, i);
        if (k >= 0) syncEquipped(p, k);
    }

    /** Salin rekaman box yang terpasang di posisi k ke EQUIPPED_COPY (dipanggil otomatis setelah edit). */
    static void syncEquipped(byte[] p, int k) {
        int idx = equippedIndex(p, k);
        if (idx == NO_INDEX || idx >= EQUIP_COUNT) return;
        System.arraycopy(p, off(idx), p, EQUIPPED_COPY + k * EQUIP_SIZE, EQUIP_SIZE);
    }

    /**
     * Hapus equipment. Hanya rekaman TERAKHIR yang boleh dihapus dan tidak boleh sedang dipakai, agar Equipment Box
     * tidak berlubang dan tidak ada indeks lain yang bergeser.
     */
    public static void removeLast(byte[] p, int i) {
        if (isEmpty(p, i)) throw new ValidationException("Slot ini sudah kosong.");
        int k = equippedSlot(p, i);
        if (k >= 0) throw new ValidationException("Equipment sedang dipakai (" + equippedLabel(k) + "); lepas dulu di game.");
        if (i != lastUsed(p)) {
            throw new ValidationException("Hanya equipment terakhir di box (slot " + (lastUsed(p) + 1) + ") yang bisa dihapus, agar urutan box tidak berlubang. Ganti isinya sebagai alternatif.");
        }
        int o = off(i);
        for (int b = 0; b < EQUIP_SIZE; b++) p[o + b] = 0;
    }

    public static String equippedLabel(int k) {
        switch (k) {
            case 0: return "Senjata";
            case 1: return "Chest";
            case 2: return "Arms";
            case 3: return "Waist";
            case 4: return "Legs";
            case 5: return "Head";
            case 6: return "Talisman";
            default: return "?";
        }
    }
}
