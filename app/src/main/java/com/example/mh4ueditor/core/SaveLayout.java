package com.example.mh4ueditor.core;

/**
 * Tata letak buffer plaintext user1 (81.408 byte). Semua offset SUDAH termasuk header plaintext 8 byte
 * (magic 2 + key 2 + checksum 4); angka heksadesimal di komentar adalah offset yang dipakai mh4edit 1.0.2.
 * Seluruh offset diverifikasi terhadap save MH4U asli (lihat VALIDATION.md).
 */
public final class SaveLayout {
    private SaveLayout() {}

    public static final int SAVE_SIZE = 81408;
    public static final int BASE = 8;

    public static final int PROFILE = BASE;                    // 0x0000, 0x40 byte
    public static final int PROFILE_SIZE = 0x40;

    public static final int EQUIPPED_COUNT = 7;                // weapon, chest, arms, waist, legs, head, talisman
    public static final int EQUIPPED_COPY = BASE + 0x40;       // 0x0040, 7 x 28 byte: salinan equipment yang sedang dipakai
    public static final int EQUIPPED_INDEX = BASE + 0x104;     // 0x0104, 7 x u16 indeks ke Equipment Box (0xFFFF = kosong)

    public static final int ITEM_BOX = BASE + 0x15E;           // 0x015E
    public static final int ITEM_COUNT = 1400;
    public static final int ITEM_SIZE = 4;                     // u16 id (11 bit rendah) + u16 jumlah

    public static final int EQUIP_BOX = BASE + 0x173E;         // 0x173E
    public static final int EQUIP_COUNT = 1400;
    public static final int EQUIP_SIZE = 28;

    public static final int PALICO_MAIN = BASE + 0xC4B0;       // 0xC4B0, 1 rekaman
    public static final int PALICO_TEAM = BASE + 0xF338;       // 0xF338, 55 rekaman berurutan (5 tim + 50 cadangan)
    public static final int PALICO_COUNT = 56;                 // indeks 0 = utama, 1..55 = PALICO_TEAM
    public static final int PALICO_SIZE = 232;

    public static final int GUILD_QUEST = BASE + 0xDCA8;       // 0xDCA8
    public static final int GUILD_QUEST_COUNT = 10;
    public static final int GUILD_QUEST_SIZE = 304;
}
