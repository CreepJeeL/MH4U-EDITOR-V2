package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.GUILD_QUEST;
import static com.example.mh4ueditor.core.SaveLayout.GUILD_QUEST_COUNT;
import static com.example.mh4ueditor.core.SaveLayout.GUILD_QUEST_SIZE;

/**
 * Guild Quest aktif: 10 slot x 304 byte. Medan yang dikenal (menurut mh4edit): pemilik (UTF-16LE, 24 byte) di 0x00,
 * ID quest (u64) di 0x18, bias senjata/seri armor/tipe armor di 0x25/0x26/0x27, monster A di 0x28, monster B di 0x50,
 * level awal/kini di 0x128/0x129. Quest hanya bisa DIEDIT, tidak dibuat dari nol (sisa 290+ byte tidak dikenal).
 * ID quest ditampilkan tetapi tidak diedit.
 */
public final class GuildQuests {
    /** Batas level yang saya asumsikan (level Guild Quest MH4U maksimum 140). Belum diverifikasi dari data game. */
    public static final int LEVEL_MAX = 140;
    public static final int OWNER_BYTES = 24;
    public static final int OWNER_MAX_CHARS = 12;

    private GuildQuests() {}

    /** Nilai medan Guild Quest yang bisa diedit/ditampilkan. */
    public static final class Quest {
        public String owner;
        public long id;
        public int weaponBias;
        public int armorSeriesBias;
        public int armorTypeBias;
        public int monsterA;
        public int monsterB;
        public int initialLevel;
        public int currentLevel;
    }

    static int off(int i) {
        if (i < 0 || i >= GUILD_QUEST_COUNT) throw new ValidationException("Slot Guild Quest di luar rentang (1–" + GUILD_QUEST_COUNT + ").");
        return GUILD_QUEST + i * GUILD_QUEST_SIZE;
    }

    public static boolean isEmpty(byte[] p, int i) { return Bytes.allZero(p, off(i), GUILD_QUEST_SIZE); }

    public static int usedCount(byte[] p) {
        int n = 0;
        for (int i = 0; i < GUILD_QUEST_COUNT; i++) if (!isEmpty(p, i)) n++;
        return n;
    }

    public static Quest read(byte[] p, int i) {
        int o = off(i);
        Quest q = new Quest();
        q.owner = Bytes.readName(p, o, OWNER_BYTES);
        q.id = Bytes.u64(p, o + 0x18);
        q.weaponBias = Bytes.u8(p, o + 0x25);
        q.armorSeriesBias = Bytes.u8(p, o + 0x26);
        q.armorTypeBias = Bytes.u8(p, o + 0x27);
        q.monsterA = Bytes.u8(p, o + 0x28);
        q.monsterB = Bytes.u8(p, o + 0x50);
        q.initialLevel = Bytes.u8(p, o + 0x128);
        q.currentLevel = Bytes.u8(p, o + 0x129);
        return q;
    }

    /** Tulis perubahan. Hanya medan yang berubah yang divalidasi dan ditulis; ID quest tidak pernah diubah. */
    public static void write(byte[] p, int i, Quest q, NameTables names) {
        if (isEmpty(p, i)) throw new ValidationException("Slot Guild Quest ini kosong; quest tidak bisa dibuat dari nol.");
        Quest cur = read(p, i);
        int o = off(i);
        if (!cur.owner.equals(q.owner)) {
            String problem = Bytes.nameProblem(q.owner, OWNER_MAX_CHARS, false);
            if (problem != null) throw new ValidationException("Pemilik quest: " + problem);
        }
        checkRange(cur.weaponBias, q.weaponBias, names.gqWeaponBias.length, "Bias senjata");
        checkRange(cur.armorSeriesBias, q.armorSeriesBias, names.gqArmorSeriesBias.length, "Bias seri armor");
        checkRange(cur.armorTypeBias, q.armorTypeBias, names.gqArmorTypeBias.length, "Bias tipe armor");
        checkRange(cur.monsterA, q.monsterA, names.monsters.length, "Monster A");
        checkRange(cur.monsterB, q.monsterB, names.monsters.length, "Monster B");
        checkRange(cur.initialLevel, q.initialLevel, LEVEL_MAX + 1, "Level awal");
        checkRange(cur.currentLevel, q.currentLevel, LEVEL_MAX + 1, "Level kini");

        if (!cur.owner.equals(q.owner)) Bytes.writeName(p, o, OWNER_BYTES, q.owner);
        if (cur.weaponBias != q.weaponBias) Bytes.putU8(p, o + 0x25, q.weaponBias);
        if (cur.armorSeriesBias != q.armorSeriesBias) Bytes.putU8(p, o + 0x26, q.armorSeriesBias);
        if (cur.armorTypeBias != q.armorTypeBias) Bytes.putU8(p, o + 0x27, q.armorTypeBias);
        if (cur.monsterA != q.monsterA) Bytes.putU8(p, o + 0x28, q.monsterA);
        if (cur.monsterB != q.monsterB) Bytes.putU8(p, o + 0x50, q.monsterB);
        if (cur.initialLevel != q.initialLevel) Bytes.putU8(p, o + 0x128, q.initialLevel);
        if (cur.currentLevel != q.currentLevel) Bytes.putU8(p, o + 0x129, q.currentLevel);
    }

    /** Nilai tak berubah selalu lolos (data asli tidak diperiksa ulang); nilai baru harus di 0..limit-1. */
    private static void checkRange(int oldValue, int newValue, int limit, String label) {
        if (oldValue == newValue) return;
        if (newValue < 0 || newValue >= limit) throw new ValidationException(label + " harus 0–" + (limit - 1) + ".");
    }
}
