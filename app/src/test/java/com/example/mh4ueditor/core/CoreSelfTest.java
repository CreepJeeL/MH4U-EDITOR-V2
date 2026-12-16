package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.*;

import com.example.mh4ueditor.Mh4uSave;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Tes mandiri (tanpa JUnit) untuk lapisan data. Dipanggil oleh JUnit (CoreSelfTestJUnit) dan bisa dijalankan langsung
 * lewat main(). Mode save asli aktif bila variabel lingkungan MH4U_USER1 menunjuk ke file user1 terenkripsi.
 */
public final class CoreSelfTest {
    private final List<String> failures = new ArrayList<String>();
    private int checks;
    private NameTables n;

    private void check(String name, boolean ok) {
        checks++;
        if (!ok) failures.add(name);
    }

    private void eq(String name, Object expected, Object actual) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) failures.add(name + " (diharapkan " + expected + ", dapat " + actual + ")");
    }

    private void throwsValidation(String name, Runnable r) {
        checks++;
        try {
            r.run();
            failures.add(name + " (seharusnya ditolak, tetapi diterima)");
        } catch (ValidationException expected) {
            // benar
        } catch (RuntimeException other) {
            failures.add(name + " (jenis galat salah: " + other + ")");
        }
    }

    private static byte[] snap(byte[] p) { return p.clone(); }

    /** Jumlah byte yang berbeda antara dua buffer. */
    private static int diffCount(byte[] a, byte[] b) {
        int d = 0;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) d++;
        return d;
    }

    private static boolean regionEquals(byte[] a, byte[] b, int o, int len) {
        for (int i = 0; i < len; i++) if (a[o + i] != b[o + i]) return false;
        return true;
    }

    public static List<String> runSynthetic() throws Exception {
        CoreSelfTest t = new CoreSelfTest();
        t.n = Fixture.names();
        t.testNames();
        t.testItems();
        t.testEquipment();
        t.testPalicos();
        t.testQuests();
        t.testValidator();
        t.testPlaceholders();
        t.testCrypto();
        System.out.println("tes sintetis: " + t.checks + " pemeriksaan, " + t.failures.size() + " gagal");
        return t.failures;
    }

    public static List<String> runRealSave(byte[] encrypted) throws Exception {
        CoreSelfTest t = new CoreSelfTest();
        t.n = Fixture.names();
        t.testRealSave(encrypted);
        System.out.println("tes save asli: " + t.checks + " pemeriksaan, " + t.failures.size() + " gagal");
        return t.failures;
    }

    // ---------------------------------------------------------------- names

    private void testNames() {
        eq("items", 1937, n.items.length);
        eq("jewels", 290, n.jewels.length);
        eq("skills", 145, n.skills.length);
        eq("monsters", 124, n.monsters.length);
        int[] lengths = {972, 956, 953, 964, 987, 15, 246, 247, 247, 216, 185, 157, 227, 198, 221, 206, 229, 185, 160, 125};
        for (int t = 1; t <= 20; t++) eq("equip tabel tipe " + t, lengths[t - 1], n.equipNames(t).length);
        int[] relics = {35, 40, 40, 35, 20, 20, 35, 35, 35, 35, 35, 30, 20, 20};
        for (int t = 7; t <= 20; t++) {
            int c = 0;
            for (String s : n.equipNames(t)) if (NameTables.isRelicName(s)) c++;
            eq("jumlah relic tipe " + t, relics[t - 7], c);
        }
        eq("nama senjata", "Iron Sword", n.equipName(7, 1));
        eq("nama legs 436", "Hunter's Greaves", n.equipName(4, 436));
        eq("nama talisman", "Pawn Talisman", n.equipName(6, 1));
        eq("waist ID 1", "Derring Belt", n.equipName(3, 1));
        eq("waist ID 164", "Garuga Coat", n.equipName(3, 164));
        eq("waist ID 175", "Velociprey Tassets", n.equipName(3, 175));
        check("relic terdeteksi", NameTables.isRelicName("Rough Edge (green)") && !NameTables.isRelicName("Iron Sword"));
        eq("gq bias senjata", 6, n.gqWeaponBias.length);
        eq("gq bias seri", 18, n.gqArmorSeriesBias.length);
        eq("gq bias tipe", 5, n.gqArmorTypeBias.length);
    }

    // ---------------------------------------------------------------- items

    private void testItems() {
        byte[] p = Fixture.build(n);
        eq("item slot0 id", 1, Items.id(p, 0));
        eq("item slot2 jumlah", 99, Items.count(p, 2));
        check("slot 3 kosong", Items.isEmpty(p, 3));
        eq("item terpakai", 5, Items.usedCount(p));

        Items.set(p, 10, 6, 3, n);
        eq("bit tinggi ID dipertahankan", 0xA806, Bytes.u16(p, ITEM_BOX + 10 * ITEM_SIZE));
        eq("jumlah ditulis", 3, Items.count(p, 10));

        throwsValidation("ID 0 ditolak", () -> Items.set(p, 3, 0, 1, n));
        throwsValidation("ID di luar tabel ditolak", () -> Items.set(p, 3, n.items.length, 1, n));
        throwsValidation("jumlah 0 ditolak", () -> Items.set(p, 3, 5, 0, n));
        throwsValidation("jumlah 100 ditolak", () -> Items.set(p, 3, 5, 100, n));
        throwsValidation("slot -1 ditolak", () -> Items.set(p, -1, 5, 1, n));
        throwsValidation("slot 1400 ditolak", () -> Items.set(p, 1400, 5, 1, n));

        int slot = Items.add(p, 2, 77, n);
        eq("add ID yang sudah ada memakai slot lama", 1, slot);
        eq("jumlah diganti", 77, Items.count(p, 1));
        slot = Items.add(p, 300, 5, n);
        eq("add ID baru mengisi slot kosong pertama (lubang)", 3, slot);

        eq("setAllCounts mengubah slot ber-ID saja", 5, Items.setAllCounts(p, 99));
        check("slot kosong tidak tersentuh", Items.isEmpty(p, 5));
        throwsValidation("setAllCounts 100 ditolak", () -> Items.setAllCounts(p, 100));

        Items.clear(p, 3);
        check("clear mengosongkan", Items.isEmpty(p, 3));

        byte[] full = Fixture.build(n);
        for (int i = 0; i < ITEM_COUNT; i++) { Bytes.putU16(full, ITEM_BOX + i * ITEM_SIZE, 1 + (i % 500)); Bytes.putU16(full, ITEM_BOX + i * ITEM_SIZE + 2, 1); }
        throwsValidation("Item Box penuh", () -> Items.add(full, 1900, 1, n));
    }

    // ---------------------------------------------------------------- equipment

    private EquipDraft draft(int type, int id) {
        EquipDraft d = new EquipDraft();
        d.type = type;
        d.id = id;
        return d;
    }

    private void testEquipment() {
        byte[] p = Fixture.build(n);
        eq("equipment terpakai", 10, Equipment.usedCount(p));
        eq("slot kosong pertama", 10, Equipment.firstEmpty(p));
        eq("equipment terakhir", 9, Equipment.lastUsed(p));
        check("normal tidak terkunci", Equipment.lockReason(p, 0, n) == null && Equipment.lockReason(p, 9, n) == null);
        check("relic lance terkunci", Equipment.lockReason(p, 7, n) != null);
        check("relic armor terkunci", Equipment.lockReason(p, 8, n) != null);
        check("slot kosong tidak terkunci", Equipment.lockReason(p, 20, n) == null);
        eq("slot pakai senjata", 0, Equipment.equippedSlot(p, 0));
        eq("tidak dipakai", -1, Equipment.equippedSlot(p, 9));

        // tambah senjata baru
        check("Hunter's Knife+ bukan relic", !NameTables.isRelicName(n.equipName(8, 2)));
        int idx = Equipment.add(p, draft(8, 2), n);
        eq("add ke slot kosong pertama", 10, idx);
        eq("tipe baru", 8, Equipment.type(p, 10));
        eq("id baru", 2, Equipment.id(p, 10));
        check("rekaman baru bersih", Bytes.allZero(p, EQUIP_BOX + 10 * EQUIP_SIZE + 4, EQUIP_SIZE - 4) && Bytes.u8(p, EQUIP_BOX + 10 * EQUIP_SIZE + 1) == 0);

        throwsValidation("relic tidak bisa dibuat", () -> Equipment.add(p, draft(10, Fixture.firstRelicId(n, 10)), n));
        throwsValidation("ID 0 ditolak", () -> Equipment.add(p, draft(7, 0), n));
        throwsValidation("ID di luar tabel ditolak", () -> Equipment.add(p, draft(6, 15), n));
        throwsValidation("tipe 0 ditolak", () -> Equipment.add(p, draft(0, 1), n));
        throwsValidation("tipe 21 ditolak", () -> Equipment.add(p, draft(21, 1), n));
        EquipDraft badJewel = draft(7, 3);
        badJewel.slots[0] = n.jewels.length;
        throwsValidation("jewel di luar tabel ditolak", () -> Equipment.add(p, badJewel, n));

        // edit slot pada armor biasa: byte tak dikenal harus utuh
        byte[] before = snap(p);
        EquipDraft d = Equipment.read(p, 9);
        d.slots[0] = 5;
        Equipment.write(p, 9, d, n);
        int o9 = EQUIP_BOX + 9 * EQUIP_SIZE;
        eq("slot 1 ditulis", 5, Bytes.u16(p, o9 + 6));
        eq("byte 4 utuh", 0x86, Bytes.u8(p, o9 + 4));
        eq("byte 5 utuh", 0xC9, Bytes.u8(p, o9 + 5));
        eq("byte 0x13 utuh", 0x40, Bytes.u8(p, o9 + 0x13));
        eq("hanya 1 byte berubah (word jewel 0 -> 5)", 1, diffCount(before, p));

        // flag fixed dipertahankan saat ID sama, dibuang saat ID berubah
        Bytes.putU16(p, o9 + 8, 0x8000 | 7);
        d = Equipment.read(p, 9);
        d.slots[1] = 9;
        Equipment.write(p, 9, d, n);
        eq("flag fixed dipertahankan", 0x8000 | 9, Bytes.u16(p, o9 + 8));
        d = Equipment.read(p, 9);
        d.id = 6;
        Equipment.write(p, 9, d, n);
        eq("ID berubah -> rekaman bersih (byte 4)", 0, Bytes.u8(p, o9 + 4));
        eq("ID berubah -> flag dibuang", 9, Bytes.u16(p, o9 + 8) & 0xffff);

        // talisman
        d = Equipment.read(p, 6);
        eq("baca skill1", 107, d.skill1Id);
        d.numSlots = 2; d.slots[0] = 3; d.skill2Id = 10; d.skill2Amount = 5;
        Equipment.write(p, 6, d, n);
        int t6 = EQUIP_BOX + 6 * EQUIP_SIZE;
        eq("numSlots", 2, Bytes.u8(p, t6 + 1));
        eq("skill2", 10, Bytes.u16(p, t6 + 0x10));
        eq("poin skill2", 5, Bytes.u16(p, t6 + 0x12));
        check("salinan terpasang talisman sinkron", regionEquals(p, p, 0, 0) && regionEquals(slice(p, t6, EQUIP_SIZE), slice(p, EQUIPPED_COPY + 6 * EQUIP_SIZE, EQUIP_SIZE), 0, EQUIP_SIZE));

        final EquipDraft tb = Equipment.read(p, 6);
        tb.numSlots = 1; // slot 1 berisi jewel, slot lain kosong -> sah; slot 2 harus kosong
        tb.slots[1] = 4;
        throwsValidation("jewel di luar numSlots ditolak", () -> Equipment.write(p, 6, tb, n));
        final EquipDraft tc = Equipment.read(p, 6);
        tc.skill1Amount = 21;
        throwsValidation("poin 21 ditolak", () -> Equipment.write(p, 6, tc, n));
        final EquipDraft td = Equipment.read(p, 6);
        td.skill1Id = 0;
        throwsValidation("skill kosong berpoin ditolak", () -> Equipment.write(p, 6, td, n));
        final EquipDraft te = Equipment.read(p, 6);
        te.numSlots = 4;
        throwsValidation("4 slot talisman ditolak", () -> Equipment.write(p, 6, te, n));

        // perlengkapan terpasang
        d = Equipment.read(p, 0);
        d.type = 13; d.id = 1;
        Equipment.write(p, 0, d, n);
        eq("senjata terpasang berganti tipe senjata", 13, Equipment.type(p, 0));
        check("salinan terpasang (senjata) sinkron", Arrays.equals(slice(p, EQUIP_BOX, EQUIP_SIZE), slice(p, EQUIPPED_COPY, EQUIP_SIZE)));
        final EquipDraft toArmor = Equipment.read(p, 0);
        toArmor.type = 1; toArmor.id = 2;
        throwsValidation("senjata terpasang tidak boleh jadi armor", () -> Equipment.write(p, 0, toArmor, n));
        final EquipDraft chestToArms = Equipment.read(p, 1);
        chestToArms.type = 2; chestToArms.id = 2;
        throwsValidation("chest terpasang tidak boleh jadi arms", () -> Equipment.write(p, 1, chestToArms, n));

        // terkunci dan kosong
        throwsValidation("relic tidak bisa ditulis", () -> Equipment.write(p, 7, Equipment.read(p, 7), n));
        throwsValidation("write ke slot kosong ditolak", () -> Equipment.write(p, 30, draft(7, 1), n));

        // hapus
        throwsValidation("hapus bukan yang terakhir ditolak", () -> Equipment.removeLast(p, 9));
        throwsValidation("hapus yang terpasang ditolak", () -> Equipment.removeLast(p, 0));
        throwsValidation("hapus slot kosong ditolak", () -> Equipment.removeLast(p, 30));
        Equipment.removeLast(p, 10);
        check("hapus yang terakhir", Equipment.isEmpty(p, 10) && Bytes.allZero(p, EQUIP_BOX + 10 * EQUIP_SIZE, EQUIP_SIZE));
        eq("lastUsed kembali", 9, Equipment.lastUsed(p));

        // add melewati slot kosong yang direferensikan indeks terpasang
        byte[] q = Fixture.build(n);
        Bytes.putU16(q, EQUIPPED_INDEX + 2 * 6, 10); // talisman "terpasang" menunjuk slot kosong 10 (data tak konsisten)
        eq("add melewati slot kosong yang direferensikan", 11, Equipment.add(q, draft(7, 2), n));

        // nilai lama yang tidak biasa tidak boleh memblokir edit field lain
        byte[] r = Fixture.build(n);
        int ro9 = EQUIP_BOX + 9 * EQUIP_SIZE;
        Bytes.putU16(r, ro9 + 6, 0x7000); // jewel idx 28672 (di luar tabel) pada slot 1
        EquipDraft e9 = Equipment.read(r, 9);
        e9.slots[1] = 4;
        Equipment.write(r, 9, e9, n);
        eq("nilai lama di luar tabel dipertahankan", 0x7000, Bytes.u16(r, ro9 + 6));
        eq("field yang diubah tertulis", 4, Bytes.u16(r, ro9 + 8));
    }

    private static byte[] slice(byte[] p, int o, int len) { return Arrays.copyOfRange(p, o, o + len); }

    // ---------------------------------------------------------------- palicos

    private void testPalicos() {
        byte[] p = Fixture.build(n);
        check("Palico utama asli", Palicos.isReal(p, 0));
        check("Palico #1 asli", Palicos.isReal(p, 1));
        check("rekaman sisa flag bukan Palico", !Palicos.isReal(p, 51));
        check("slot kosong bukan Palico", !Palicos.isReal(p, 20));
        eq("jumlah Palico asli", 2, Palicos.realCount(p));
        eq("nama utama", "Miko", Palicos.name(p, 0));
        eq("exp utama", 5460L, Palicos.exp(p, 0));
        eq("label utama", "Utama", Palicos.label(0));
        eq("label tim", "Tim #5", Palicos.label(5));
        eq("label cadangan", "Cadangan #1", Palicos.label(6));

        byte[] before = snap(p);
        Palicos.set(p, 0, "Mimi", 6000);
        eq("nama baru", "Mimi", Palicos.name(p, 0));
        eq("exp baru", 6000L, Palicos.exp(p, 0));
        int o = Palicos.off(0);
        check("sisa buffer nama dibersihkan", Bytes.allZero(p, o + 8, 16));
        for (int i = 0; i < PALICO_SIZE; i++) {
            boolean editable = i < 24 || (i >= Palicos.EXP_OFFSET && i < Palicos.EXP_OFFSET + 8);
            if (!editable && p[o + i] != before[o + i]) { failures.add("byte Palico di luar nama/exp berubah di " + i); break; }
        }
        check("Palico lain tak tersentuh", regionEquals(p, before, Palicos.off(1), PALICO_SIZE) && regionEquals(p, before, Palicos.off(51), PALICO_SIZE));

        // hanya exp berubah: sisa karakter di buffer nama Calico harus utuh
        byte[] c = Fixture.build(n);
        byte[] cb = snap(c);
        Palicos.set(c, 1, "Calico", 281);
        check("nama tak berubah -> byte nama utuh", regionEquals(c, cb, Palicos.off(1), 24));
        eq("exp Calico", 281L, Palicos.exp(c, 1));

        throwsValidation("nama 13 karakter", () -> Palicos.set(p, 0, "abcdefghijklm", 1));
        throwsValidation("nama kosong", () -> Palicos.set(p, 0, "", 1));
        throwsValidation("nama emoji", () -> Palicos.set(p, 0, "Cat\uD83D\uDE00", 1));
        throwsValidation("nama kontrol", () -> Palicos.set(p, 0, "a\u0001b", 1));
        throwsValidation("exp negatif", () -> Palicos.set(p, 0, "Mimi", -1));
        throwsValidation("exp terlalu besar", () -> Palicos.set(p, 0, "Mimi", Palicos.EXP_MAX_EDIT + 1));
        throwsValidation("rekaman sisa flag tidak diedit", () -> Palicos.set(p, 51, "Test", 1));
        throwsValidation("slot kosong tidak diedit", () -> Palicos.set(p, 20, "Test", 1));
        Palicos.set(p, 0, "Mimi", Palicos.EXP_MAX_EDIT);
        eq("exp batas atas diterima", Palicos.EXP_MAX_EDIT, Palicos.exp(p, 0));
        Palicos.set(p, 0, "123456789012", 0);
        eq("nama 12 karakter diterima", "123456789012", Palicos.name(p, 0));
    }

    // ---------------------------------------------------------------- guild quests

    private void testQuests() {
        byte[] p = Fixture.build(n);
        check("slot 0 kosong", GuildQuests.isEmpty(p, 0));
        check("slot 2 terisi", !GuildQuests.isEmpty(p, 2));
        eq("jumlah quest", 1, GuildQuests.usedCount(p));
        GuildQuests.Quest q = GuildQuests.read(p, 2);
        eq("owner", "Hunter", q.owner);
        eq("id", 0x1122334455667788L, q.id);
        eq("monster A", 11, q.monsterA);
        eq("level kini", 12, q.currentLevel);

        byte[] before = snap(p);
        q.owner = "Boss"; q.monsterA = 12; q.currentLevel = 13; q.weaponBias = 2;
        GuildQuests.write(p, 2, q, n);
        GuildQuests.Quest after = GuildQuests.read(p, 2);
        eq("owner baru", "Boss", after.owner);
        eq("monster A baru", 12, after.monsterA);
        eq("level baru", 13, after.currentLevel);
        eq("bias baru", 2, after.weaponBias);
        eq("ID quest tidak berubah", 0x1122334455667788L, after.id);
        int g = GUILD_QUEST + 2 * GUILD_QUEST_SIZE;
        for (int i = 0; i < GUILD_QUEST_SIZE; i++) {
            boolean editable = i < 24 || (i >= 0x25 && i < 0x29) || i == 0x50 || i == 0x128 || i == 0x129;
            if (!editable && p[g + i] != before[g + i]) { failures.add("byte quest di luar medan berubah di 0x" + Integer.toHexString(i)); break; }
        }
        check("quest lain tak tersentuh", regionEquals(p, before, GUILD_QUEST, 2 * GUILD_QUEST_SIZE));

        final GuildQuests.Quest bad = GuildQuests.read(p, 2);
        bad.monsterA = n.monsters.length;
        throwsValidation("monster di luar tabel", () -> GuildQuests.write(p, 2, bad, n));
        final GuildQuests.Quest lv = GuildQuests.read(p, 2);
        lv.currentLevel = GuildQuests.LEVEL_MAX + 1;
        throwsValidation("level melebihi batas", () -> GuildQuests.write(p, 2, lv, n));
        final GuildQuests.Quest wb = GuildQuests.read(p, 2);
        wb.weaponBias = 6;
        throwsValidation("bias senjata di luar tabel", () -> GuildQuests.write(p, 2, wb, n));
        final GuildQuests.Quest ow = GuildQuests.read(p, 2);
        ow.owner = "abcdefghijklm";
        throwsValidation("owner 13 karakter", () -> GuildQuests.write(p, 2, ow, n));
        throwsValidation("slot kosong tidak bisa ditulis", () -> GuildQuests.write(p, 0, GuildQuests.read(p, 2), n));

        // nilai lama di luar tabel tidak memblokir edit field lain
        byte[] r = Fixture.build(n);
        Bytes.putU8(r, GUILD_QUEST + 2 * GUILD_QUEST_SIZE + 0x26, 0x20);
        GuildQuests.Quest odd = GuildQuests.read(r, 2);
        odd.currentLevel = 20;
        GuildQuests.write(r, 2, odd, n);
        eq("nilai lama tak biasa dipertahankan", 0x20, GuildQuests.read(r, 2).armorSeriesBias);
        eq("field lain tetap bisa diubah", 20, GuildQuests.read(r, 2).currentLevel);
    }

    // ---------------------------------------------------------------- validator

    private static boolean hasCode(List<Issue> list, String code) {
        for (Issue i : list) if (i.code.equals(code)) return true;
        return false;
    }

    private void testValidator() {
        byte[] orig = Fixture.build(n);
        List<Issue> base = SaveValidator.validate(orig, n);
        eq("fixture bersih (tanpa temuan)", "[]", base.toString());

        // skenario edit sah
        byte[] p = snap(orig);
        Items.add(p, 300, 5, n);
        Equipment.add(p, draft(7, 3), n);
        EquipDraft d = Equipment.read(p, 0);
        d.slots[0] = 2;
        Equipment.write(p, 0, d, n);
        Palicos.set(p, 0, "Mimi", 6000);
        GuildQuests.Quest q = GuildQuests.read(p, 2);
        q.currentLevel = 14;
        GuildQuests.write(p, 2, q, n);
        SaveValidator.Report r = SaveValidator.check(orig, p, n);
        check("edit sah boleh diekspor", r.canExport());
        eq("item berubah", 1, r.itemSlots);
        eq("equipment berubah (baru + senjata terpasang)", 2, r.equipRecords);
        eq("salinan terpasang berubah", 1, r.equippedCopies);
        eq("palico berubah", 1, r.palicos);
        eq("quest berubah", 1, r.quests);
        check("ada ringkasan", r.hasChanges() && r.changeSummary().contains("Item Box"));
        check("byte penanda tak dikenal utuh", p[Fixture.UNKNOWN_A] == 0x5A && p[Fixture.UNKNOWN_B] == (byte) 0xA5 && p[Fixture.UNKNOWN_C] == 0x77);

        check("tanpa perubahan", !SaveValidator.check(orig, snap(orig), n).hasChanges());

        // penjaga: byte di luar area yang boleh diedit
        int[] outside = {Fixture.UNKNOWN_A, Fixture.UNKNOWN_B, Fixture.UNKNOWN_C, PROFILE + 44, EQUIPPED_INDEX,
            Palicos.off(0) + 0x28, GUILD_QUEST + 2 * GUILD_QUEST_SIZE + 0x30, GUILD_QUEST + 2 * GUILD_QUEST_SIZE + 0x18};
        for (int off : outside) {
            byte[] bad = snap(orig);
            bad[off] ^= 0x01;
            SaveValidator.Report br = SaveValidator.check(orig, bad, n);
            check("penjaga memblokir offset 0x" + Integer.toHexString(off), !br.canExport() && hasCode(br.blocking, "GUARD:OUTSIDE"));
        }
        // salinan terpasang tidak sinkron (edit rekaman tanpa sinkronisasi)
        byte[] desync = snap(orig);
        Bytes.putU16(desync, EQUIP_BOX + 2, 5);
        SaveValidator.Report dr = SaveValidator.check(orig, desync, n);
        check("salinan tidak sinkron diblokir", !dr.canExport() && hasCode(dr.blocking, "EQUIPPED:0:COPY"));
        // jumlah item > 99
        byte[] big = snap(orig);
        Bytes.putU16(big, ITEM_BOX + 2, 150);
        SaveValidator.Report bg = SaveValidator.check(orig, big, n);
        check("jumlah item 150 diblokir", !bg.canExport() && hasCode(bg.blocking, "ITEM:0:COUNT"));
        // indeks terpasang ke tipe yang salah
        byte[] wrongType = snap(orig);
        Bytes.putU16(wrongType, EQUIPPED_INDEX + 2, 2);
        check("indeks terpasang bertipe salah diblokir", hasCode(SaveValidator.check(orig, wrongType, n).blocking, "EQUIPPED:1:TYPE"));
        // masalah yang sudah ada di save asli tidak memblokir
        byte[] flawed = snap(orig);
        Bytes.putU16(flawed, ITEM_BOX + 20 * ITEM_SIZE, 1);
        Bytes.putU16(flawed, ITEM_BOX + 20 * ITEM_SIZE + 2, 150);
        byte[] flawedEdited = snap(flawed);
        Items.set(flawedEdited, 3, 5, 5, n);
        SaveValidator.Report fr = SaveValidator.check(flawed, flawedEdited, n);
        check("masalah bawaan tidak memblokir", fr.canExport());
        check("masalah bawaan dihitung", fr.preexisting >= 1);
        // ukuran salah
        check("ukuran salah diblokir", !SaveValidator.check(orig, new byte[10], n).canExport());
    }


    // ---------------------------------------------------------------- placeholder (dummy)

    private static int firstPlaceholder(String[] table) {
        for (int i = 1; i < table.length; i++) if (NameTables.isPlaceholderName(table[i])) return i;
        return -1;
    }

    private void testPlaceholders() {
        check("dummy706 adalah placeholder", NameTables.isPlaceholderName("dummy706"));
        check("DUMMY adalah placeholder", NameTables.isPlaceholderName("DUMMY"));
        check("dummy adalah placeholder", NameTables.isPlaceholderName("dummy"));
        check("Dummy1352 adalah placeholder", NameTables.isPlaceholderName(" Dummy1352 "));
        check("nama yang memuat 'dummy' tetap valid", !NameTables.isPlaceholderName("Dummy Plate") && !NameTables.isPlaceholderName("dummyX"));
        check("nama biasa/null bukan placeholder", !NameTables.isPlaceholderName("Iron Sword") && !NameTables.isPlaceholderName(null));

        // data nyata mh4edit memang berisi placeholder di tabel armor dan item
        int total = 0;
        for (int t = 1; t <= 20; t++) for (String name : n.equipNames(t)) if (NameTables.isPlaceholderName(name)) total++;
        eq("jumlah placeholder pada tabel equipment", 186, total);
        eq("placeholder pertama tabel Legs", 404, firstPlaceholder(n.equipNames(4)));
        eq("placeholder pertama tabel item", 84, firstPlaceholder(n.items));

        final byte[] p = Fixture.build(n);
        final int legsDummy = firstPlaceholder(n.equipNames(4));
        final int waistDummy = firstPlaceholder(n.equipNames(3));
        final int weaponDummy = firstPlaceholder(n.equipNames(7));
        final int itemDummy = firstPlaceholder(n.items);
        throwsValidation("armor Legs placeholder ditolak", () -> Equipment.add(p, draft(4, legsDummy), n));
        throwsValidation("armor Waist placeholder ditolak", () -> Equipment.add(p, draft(3, waistDummy), n));
        throwsValidation("senjata placeholder ditolak", () -> Equipment.add(p, draft(7, weaponDummy), n));
        throwsValidation("item placeholder ditolak (add)", () -> Items.add(p, itemDummy, 1, n));
        throwsValidation("item placeholder ditolak (set)", () -> Items.set(p, 3, itemDummy, 1, n));
        // mengganti ID rekaman yang ada ke placeholder juga ditolak
        final EquipDraft toDummy = Equipment.read(p, 4); // legs terpasang
        toDummy.id = legsDummy;
        throwsValidation("ganti ID legs ke placeholder ditolak", () -> Equipment.write(p, 4, toDummy, n));
        eq("rekaman legs tidak berubah setelah penolakan", 1, Equipment.id(p, 4));

        // ID asli persis di sebelah placeholder tetap diterima
        check("Legs 403 bukan placeholder", !NameTables.isPlaceholderName(n.equipNames(4)[legsDummy - 1]));
        int slot = Equipment.add(p, draft(4, legsDummy - 1), n);
        eq("Legs asli di sebelah placeholder diterima", legsDummy - 1, Equipment.id(p, slot));

        // rekaman yang SUDAH berisi ID placeholder: terkunci + peringatan, bukan galat
        byte[] q = Fixture.build(n);
        int o = EQUIP_BOX + 12 * EQUIP_SIZE;
        Bytes.putU8(q, o, 4);
        Bytes.putU16(q, o + 2, legsDummy);
        check("rekaman placeholder terkunci", Equipment.lockReason(q, 12, n) != null);
        throwsValidation("rekaman placeholder tidak bisa diedit", () -> Equipment.write(q, 12, Equipment.read(q, 12), n));
        Bytes.putU16(q, ITEM_BOX + 20 * ITEM_SIZE, itemDummy);
        Bytes.putU16(q, ITEM_BOX + 20 * ITEM_SIZE + 2, 1);
        List<Issue> issues = SaveValidator.validate(q, n);
        check("validator: peringatan DUMMY equipment", hasCode(issues, "EQUIP:12:DUMMY"));
        check("validator: peringatan DUMMY item", hasCode(issues, "ITEM:20:DUMMY"));
        boolean anyError = false;
        for (Issue is : issues) if (is.severity == Issue.Severity.ERROR) anyError = true;
        check("placeholder bawaan hanya peringatan, bukan galat", !anyError);
        check("placeholder bawaan tidak memblokir ekspor", SaveValidator.check(q, q.clone(), n).canExport());
    }

    // ---------------------------------------------------------------- crypto (kelas Mh4uSave)

    private void testCrypto() {
        byte[] plain = Fixture.build(n);
        Mh4uSave s = Mh4uSave.fromPlain(plain, Fixture.KEY);
        byte[] enc = s.encryptVerified();
        eq("ukuran terenkripsi", SAVE_SIZE, enc.length);
        check("terenkripsi berbeda dari plaintext", !Arrays.equals(enc, plain));
        Mh4uSave back = Mh4uSave.decrypt(enc);
        byte[] dec = back.buffer();
        eq("save key", Fixture.KEY, back.getSaveKey());
        eq("magic", 16, Bytes.u16(dec, 0));
        check("isi plaintext identik", Arrays.equals(Arrays.copyOfRange(dec, 8, dec.length), Arrays.copyOfRange(plain, 8, plain.length)));
        check("enkripsi deterministik", Arrays.equals(back.encrypt(), enc));
        check("buffer() adalah referensi langsung", back.buffer() == dec);
        // edit lewat buffer() masuk ke hasil enkripsi
        Items.set(back.buffer(), 3, 5, 5, n);
        byte[] enc2 = back.encryptVerified();
        check("edit tercermin setelah enkripsi", Items.id(Mh4uSave.decrypt(enc2).buffer(), 3) == 5);
        // file rusak harus ditolak
        byte[] c1 = enc.clone(); c1[0] ^= 0x10;
        byte[] c2 = enc.clone(); c2[40000] ^= 0x01;
        byte[] c3 = enc.clone(); c3[SAVE_SIZE - 1] = (byte) (c3[SAVE_SIZE - 1] ^ 0x80);
        check("blok awal rusak ditolak", rejects(c1));
        check("blok tengah rusak ditolak", rejects(c2));
        check("blok akhir rusak ditolak", rejects(c3));
        check("ukuran salah ditolak", rejects(new byte[100]));
        check("fromPlain ukuran salah ditolak", throwsIllegal(() -> Mh4uSave.fromPlain(new byte[10], 1)));
    }

    private static boolean rejects(byte[] data) { return throwsIllegal(() -> Mh4uSave.decrypt(data)); }

    private static boolean throwsIllegal(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    // ---------------------------------------------------------------- save asli (opsional)

    private void testRealSave(byte[] file) {
        Mh4uSave s = Mh4uSave.decrypt(file);
        byte[] p = s.buffer();
        byte[] orig = snap(p);
        check("round-trip terenkripsi IDENTIK dengan file asli", Arrays.equals(s.encrypt(), file));
        check("encryptVerified identik dengan file asli", Arrays.equals(s.encryptVerified(), file));

        Profile pr = Profile.read(p);
        System.out.println("  profil: " + pr.name + " HR " + pr.hunterRank + " HRP " + pr.hunterRankPoints + " zenny " + pr.funds);
        check("nama hunter terbaca", pr.name.length() > 0);

        List<Issue> issues = SaveValidator.validate(p, n);
        for (Issue is : issues) System.out.println("  temuan: " + is);
        int errors = 0;
        for (Issue is : issues) if (is.severity == Issue.Severity.ERROR) errors++;
        eq("save asli tanpa GALAT struktur", 0, errors);
        System.out.println("  item " + Items.usedCount(p) + ", equipment " + Equipment.usedCount(p) + ", palico asli " + Palicos.realCount(p) + ", quest " + GuildQuests.usedCount(p));
        for (int k = 0; k < EQUIPPED_COUNT; k++) {
            int idx = Equipment.equippedIndex(p, k);
            if (idx == Equipment.NO_INDEX) continue;
            check("salinan terpasang " + k + " identik dgn box", Arrays.equals(slice(p, EQUIP_BOX + idx * EQUIP_SIZE, EQUIP_SIZE), slice(p, EQUIPPED_COPY + k * EQUIP_SIZE, EQUIP_SIZE)));
        }
        check("tanpa edit = tanpa perubahan", !SaveValidator.check(orig, p, n).hasChanges());

        // rangkaian edit nyata
        int newItem = Items.add(p, 300, 5, n);
        int firstFree = Equipment.firstEmpty(p);
        int added = Equipment.add(p, draft(7, 3), n);
        eq("equipment baru di slot kosong pertama", firstFree, added);
        int weaponIdx = Equipment.equippedIndex(p, 0);
        if (weaponIdx != Equipment.NO_INDEX && Equipment.lockReason(p, weaponIdx, n) == null) {
            EquipDraft d = Equipment.read(p, weaponIdx);
            d.slots[0] = 1;
            Equipment.write(p, weaponIdx, d, n);
        }
        for (int i = 0; i < PALICO_COUNT; i++) {
            if (Palicos.isReal(p, i)) { Palicos.set(p, i, Palicos.name(p, i), Palicos.exp(p, i) + 1); break; }
        }
        SaveValidator.Report r = SaveValidator.check(orig, p, n);
        System.out.println("  perubahan: " + r.changeSummary().replace('\n', ' '));
        for (Issue is : r.blocking) System.out.println("  BLOKIR: " + is);
        for (Issue is : r.warnings) System.out.println("  peringatan baru: " + is);
        check("edit pada save asli lolos validasi", r.canExport());
        byte[] out = s.encryptVerified();
        Mh4uSave reopened = Mh4uSave.decrypt(out);
        check("hasil ekspor terbuka kembali", Arrays.equals(Arrays.copyOfRange(reopened.buffer(), 8, SAVE_SIZE), Arrays.copyOfRange(p, 8, SAVE_SIZE)));
        check("item baru terbaca setelah ekspor", Items.id(reopened.buffer(), newItem) == 300);
        check("equipment baru terbaca setelah ekspor", Equipment.type(reopened.buffer(), added) == 7 && Equipment.id(reopened.buffer(), added) == 3);
        int changedBytes = diffCount(orig, p);
        System.out.println("  total byte plaintext berubah: " + changedBytes);
        check("jumlah byte berubah kecil (< 100)", changedBytes < 100);
        check("semua byte berubah di area yang diizinkan", r.canExport());
    }

    // ---------------------------------------------------------------- main

    public static void main(String[] args) throws Exception {
        List<String> all = new ArrayList<String>(runSynthetic());
        String path = System.getenv("MH4U_USER1");
        if (path != null && new File(path).isFile()) {
            all.addAll(runRealSave(Files.readAllBytes(new File(path).toPath())));
        } else {
            System.out.println("(MH4U_USER1 tidak diset: tes save asli dilewati)");
        }
        for (String f : all) System.out.println("GAGAL: " + f);
        System.out.println(all.isEmpty() ? "SEMUA TES LULUS" : all.size() + " TES GAGAL");
        if (!all.isEmpty()) System.exit(1);
    }
}
