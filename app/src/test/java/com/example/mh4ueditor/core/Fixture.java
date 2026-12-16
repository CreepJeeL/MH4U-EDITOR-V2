package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** Save sintetis berbentuk realistis (struktur diambil dari save MH4U asli) + pemuat tabel nama dari assets. */
final class Fixture {
    static final int KEY = 0x1234;
    /** Byte penanda di area yang tidak dikenal; tidak boleh pernah berubah akibat edit apa pun. */
    static final int UNKNOWN_A = BASE + 0x120, UNKNOWN_B = BASE + 0xC100, UNKNOWN_C = SAVE_SIZE - 1;

    private Fixture() {}

    static NameTables names() throws IOException {
        File root = new File("src/main/assets");
        if (!root.isDirectory()) root = new File("app/src/main/assets");
        if (!root.isDirectory()) throw new IOException("Folder assets tidak ditemukan dari " + new File(".").getAbsolutePath());
        final File assets = root;
        return NameTables.load(new NameTables.LineSource() {
            @Override public List<String> readLines(String path) throws IOException {
                return Files.readAllLines(new File(assets, path).toPath(), StandardCharsets.UTF_8);
            }
        });
    }

    static int firstRelicId(NameTables n, int type) {
        String[] t = n.equipNames(type);
        for (int i = 0; i < t.length; i++) if (NameTables.isRelicName(t[i])) return i;
        throw new IllegalStateException("tidak ada relic pada tipe " + type);
    }

    private static void equip(byte[] p, int i, int type, int id) {
        int o = EQUIP_BOX + i * EQUIP_SIZE;
        Bytes.putU8(p, o, type);
        Bytes.putU16(p, o + 2, id);
    }

    /** Indeks equipment: 0..6 terpasang (senjata, chest, arms, waist, legs, head, talisman); 7 relic lance; 8 relic legs; 9 chest biasa dgn byte tak dikenal. */
    static byte[] build(NameTables n) {
        byte[] p = new byte[SAVE_SIZE];
        p[UNKNOWN_A] = 0x5A; p[UNKNOWN_B] = (byte) 0xA5; p[UNKNOWN_C] = 0x77;

        Bytes.writeName(p, PROFILE, 24, "Tester");
        Bytes.putU16(p, PROFILE + 44, 5);
        Bytes.putU16(p, PROFILE + 48, 1234);
        Bytes.putU16(p, PROFILE + 52, 9999);

        item(p, 0, 1, 1); item(p, 1, 2, 50); item(p, 2, 8, 99); item(p, 4, 9, 9);
        Bytes.putU16(p, ITEM_BOX + 10 * ITEM_SIZE, 0xA805); // bit tinggi tak dikenal + id 5
        Bytes.putU16(p, ITEM_BOX + 10 * ITEM_SIZE + 2, 3);

        equip(p, 0, 7, 1); equip(p, 1, 1, 1); equip(p, 2, 2, 1); equip(p, 3, 3, 1); equip(p, 4, 4, 1); equip(p, 5, 5, 1);
        equip(p, 6, 6, 1);
        int to = EQUIP_BOX + 6 * EQUIP_SIZE;
        Bytes.putU8(p, to + 1, 1);
        Bytes.putU16(p, to + 0x0C, 107); Bytes.putU16(p, to + 0x0E, 4);
        equip(p, 7, 10, firstRelicId(n, 10));
        int ro = EQUIP_BOX + 7 * EQUIP_SIZE;
        Bytes.putU8(p, ro + 0x0C, 1); Bytes.putU8(p, ro + 0x0D, 4); Bytes.putU8(p, ro + 0x10, 5); Bytes.putU8(p, ro + 0x11, 1);
        equip(p, 8, 4, 436);
        int lo = EQUIP_BOX + 8 * EQUIP_SIZE;
        Bytes.putU16(p, lo + 6, 0x80CE);
        Bytes.putU8(p, lo + 0x0C, 0x17); Bytes.putU8(p, lo + 0x0D, 0x0A); Bytes.putU8(p, lo + 0x10, 5); Bytes.putU8(p, lo + 0x11, 1);
        equip(p, 9, 1, 5);
        int co = EQUIP_BOX + 9 * EQUIP_SIZE;
        Bytes.putU8(p, co + 4, 0x86); Bytes.putU8(p, co + 5, 0xC9); Bytes.putU8(p, co + 0x13, 0x40);

        for (int k = 0; k < EQUIPPED_COUNT; k++) {
            Bytes.putU16(p, EQUIPPED_INDEX + 2 * k, k);
            Equipment.syncEquipped(p, k);
        }

        palico(p, 0, "Miko", 5460, false);
        palico(p, 1, "Calico", 280, true);
        int so = Palicos.off(51); // rekaman sisa flag, bukan Palico
        Bytes.putU8(p, so, 3); Bytes.putU8(p, so + 1, 2); Bytes.putU8(p, so + 4, 3); Bytes.putU8(p, so + 8, 1);

        int g = GUILD_QUEST + 2 * GUILD_QUEST_SIZE;
        Bytes.writeName(p, g, 24, "Hunter");
        Bytes.putU64(p, g + 0x18, 0x1122334455667788L);
        Bytes.putU8(p, g + 0x25, 1); Bytes.putU8(p, g + 0x26, 7); Bytes.putU8(p, g + 0x27, 2);
        Bytes.putU8(p, g + 0x28, 11); Bytes.putU8(p, g + 0x50, 0);
        Bytes.putU8(p, g + 0x128, 10); Bytes.putU8(p, g + 0x129, 12);
        for (int i = 0x30; i < 0x40; i++) p[g + i] = (byte) (i * 7);
        for (int i = 0x100; i < 0x120; i++) p[g + i] = (byte) (i * 3 + 1);
        for (int i = 0x12A; i < 0x130; i++) p[g + i] = (byte) (0xE0 + i);
        return p;
    }

    private static void item(byte[] p, int slot, int id, int count) {
        Bytes.putU16(p, ITEM_BOX + slot * ITEM_SIZE, id);
        Bytes.putU16(p, ITEM_BOX + slot * ITEM_SIZE + 2, count);
    }

    private static void palico(byte[] p, int i, String name, long exp, boolean junkAfterName) {
        int o = Palicos.off(i);
        Bytes.writeName(p, o, 24, name);
        if (junkAfterName) { // sisa karakter di buffer nama, seperti pada save asli
            byte[] lil = "Lil ".getBytes(StandardCharsets.UTF_16LE);
            System.arraycopy(lil, 0, p, o + 0x10, lil.length);
        }
        Bytes.putU8(p, o + 0x28, 0x63);
        for (int b = 0x30; b < 0x40; b++) p[o + b] = (byte) (b + i);
        Bytes.putU64(p, o + Palicos.EXP_OFFSET, exp);
        Bytes.putU8(p, o + 0xE0, 0x1A);
    }
}
