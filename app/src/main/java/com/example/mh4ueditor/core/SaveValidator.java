package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validasi struktur save dan penjaga perubahan. Prinsip: masalah yang SUDAH ADA di save asli tidak memblokir ekspor
 * (bukan kita yang menyebabkannya); hanya masalah BARU akibat edit, atau byte di luar area yang boleh diedit, yang memblokir.
 */
public final class SaveValidator {
    private SaveValidator() {}

    /** Hasil pemeriksaan sebelum ekspor. */
    public static final class Report {
        public final List<Issue> blocking = new ArrayList<Issue>();
        public final List<Issue> warnings = new ArrayList<Issue>();
        public int preexisting;
        public int itemSlots, equipRecords, equippedCopies, palicos, quests;

        public boolean canExport() { return blocking.isEmpty(); }

        public boolean hasChanges() { return itemSlots + equipRecords + equippedCopies + palicos + quests > 0; }

        /** Ringkasan perubahan dalam bahasa Indonesia. */
        public String changeSummary() {
            if (!hasChanges()) return "Tidak ada perubahan data.";
            StringBuilder sb = new StringBuilder();
            if (itemSlots > 0) sb.append("• Item Box: ").append(itemSlots).append(" slot berubah\n");
            if (equipRecords > 0) sb.append("• Equipment Box: ").append(equipRecords).append(" rekaman berubah\n");
            if (equippedCopies > 0) sb.append("• Salinan equipment terpasang: ").append(equippedCopies).append(" disinkronkan\n");
            if (palicos > 0) sb.append("• Palico: ").append(palicos).append(" berubah\n");
            if (quests > 0) sb.append("• Guild Quest: ").append(quests).append(" berubah\n");
            return sb.toString().trim();
        }
    }

    public static List<Issue> validate(byte[] p, NameTables n) {
        List<Issue> out = new ArrayList<Issue>();
        if (p.length != SAVE_SIZE) {
            out.add(new Issue(Issue.Severity.ERROR, "SIZE", "Ukuran data " + p.length + " byte, seharusnya " + SAVE_SIZE + "."));
            return out;
        }
        checkItems(p, n, out);
        checkEquipment(p, n, out);
        checkEquipped(p, out);
        checkPalicos(p, out);
        checkQuests(p, n, out);
        return out;
    }

    private static void checkItems(byte[] p, NameTables n, List<Issue> out) {
        for (int i = 0; i < ITEM_COUNT; i++) {
            int id = Items.id(p, i);
            int count = Items.count(p, i);
            if (count > Items.MAX_COUNT) {
                out.add(new Issue(Issue.Severity.ERROR, "ITEM:" + i + ":COUNT", "Item Box slot " + (i + 1) + ": jumlah " + count + " melebihi 99."));
            }
            if (id >= n.items.length) {
                out.add(new Issue(Issue.Severity.WARNING, "ITEM:" + i + ":ID", "Item Box slot " + (i + 1) + ": ID " + id + " tidak ada di tabel nama."));
            }
            if (count > 0 && id > 0 && id < n.items.length && NameTables.isPlaceholderName(n.items[id])) {
                out.add(new Issue(Issue.Severity.WARNING, "ITEM:" + i + ":DUMMY", "Item Box slot " + (i + 1) + ": ID " + id + " bernama placeholder (dummy); tabel nama mungkin meleset."));
            }
            if (id == 0 && count > 0) {
                out.add(new Issue(Issue.Severity.WARNING, "ITEM:" + i + ":ORPHAN", "Item Box slot " + (i + 1) + ": ada jumlah tetapi ID 0."));
            }
            if (id > 0 && count == 0) {
                out.add(new Issue(Issue.Severity.WARNING, "ITEM:" + i + ":ZERO", "Item Box slot " + (i + 1) + ": ID " + id + " dengan jumlah 0."));
            }
        }
    }

    private static void checkEquipment(byte[] p, NameTables n, List<Issue> out) {
        for (int i = 0; i < EQUIP_COUNT; i++) {
            int o = EQUIP_BOX + i * EQUIP_SIZE;
            int t = Equipment.type(p, i);
            String where = "Equipment Box slot " + (i + 1) + ": ";
            if (t == 0) {
                if (!Bytes.allZero(p, o, EQUIP_SIZE)) out.add(new Issue(Issue.Severity.WARNING, "EQUIP:" + i + ":STRAY", where + "rekaman kosong tetapi berisi sisa data."));
                continue;
            }
            if (t > 20) {
                out.add(new Issue(Issue.Severity.ERROR, "EQUIP:" + i + ":TYPE", where + "tipe " + t + " tidak dikenal."));
                continue;
            }
            int id = Equipment.id(p, i);
            if (id >= n.equipNames(t).length) {
                out.add(new Issue(Issue.Severity.WARNING, "EQUIP:" + i + ":ID", where + NameTables.typeName(t) + " ID " + id + " tidak ada di tabel nama."));
            }
            if (id < n.equipNames(t).length && NameTables.isPlaceholderName(n.equipNames(t)[id])) {
                out.add(new Issue(Issue.Severity.WARNING, "EQUIP:" + i + ":DUMMY", where + NameTables.typeName(t) + " ID " + id + " bernama placeholder (dummy); tabel nama mungkin meleset."));
            }
            for (int s = 0; s < 3; s++) {
                int jewel = Bytes.u16(p, o + 6 + 2 * s) & 0x7fff;
                if (jewel >= n.jewels.length) {
                    out.add(new Issue(Issue.Severity.WARNING, "EQUIP:" + i + ":JEWEL" + s, where + "jewel slot " + (s + 1) + " (" + jewel + ") tidak ada di tabel."));
                }
            }
            if (t == Equipment.TYPE_TALISMAN) {
                int ns = Bytes.u8(p, o + 1);
                if (ns > Equipment.MAX_TALISMAN_SLOTS) {
                    out.add(new Issue(Issue.Severity.ERROR, "EQUIP:" + i + ":NUMSLOTS", where + "talisman punya " + ns + " slot (maks 3)."));
                }
                int s1 = Bytes.u16(p, o + 0x0C), s2 = Bytes.u16(p, o + 0x10);
                if (s1 >= n.skills.length || s2 >= n.skills.length) {
                    out.add(new Issue(Issue.Severity.WARNING, "EQUIP:" + i + ":SKILL", where + "ID skill talisman di luar tabel."));
                }
                if (Bytes.u16(p, o + 0x0E) > Equipment.MAX_SKILL_POINTS || Bytes.u16(p, o + 0x12) > Equipment.MAX_SKILL_POINTS) {
                    out.add(new Issue(Issue.Severity.WARNING, "EQUIP:" + i + ":POINTS", where + "poin skill talisman di luar 0–20."));
                }
            }
        }
    }

    private static void checkEquipped(byte[] p, List<Issue> out) {
        for (int k = 0; k < EQUIPPED_COUNT; k++) {
            int idx = Equipment.equippedIndex(p, k);
            String where = "Perlengkapan terpasang (" + Equipment.equippedLabel(k) + "): ";
            if (idx == Equipment.NO_INDEX) continue;
            if (idx >= EQUIP_COUNT) {
                out.add(new Issue(Issue.Severity.ERROR, "EQUIPPED:" + k + ":INDEX", where + "indeks " + idx + " di luar Equipment Box."));
                continue;
            }
            int t = Equipment.type(p, idx);
            boolean ok = k == 0 ? Equipment.isWeaponType(t) : t == k;
            if (!ok) {
                out.add(new Issue(Issue.Severity.ERROR, "EQUIPPED:" + k + ":TYPE", where + "rekaman di slot " + (idx + 1) + " bertipe " + NameTables.typeName(t) + "."));
            }
            int co = EQUIPPED_COPY + k * EQUIP_SIZE, bo = EQUIP_BOX + idx * EQUIP_SIZE;
            for (int b = 0; b < EQUIP_SIZE; b++) {
                if (p[co + b] != p[bo + b]) {
                    out.add(new Issue(Issue.Severity.ERROR, "EQUIPPED:" + k + ":COPY", where + "salinan equipment tidak sinkron dengan Equipment Box."));
                    break;
                }
            }
        }
    }

    private static void checkPalicos(byte[] p, List<Issue> out) {
        for (int i = 0; i < PALICO_COUNT; i++) {
            if (!Palicos.isReal(p, i)) continue;
            String where = "Palico " + Palicos.label(i) + ": ";
            String problem = Bytes.nameProblem(Palicos.name(p, i), Palicos.NAME_MAX_CHARS, false);
            if (problem != null) out.add(new Issue(Issue.Severity.WARNING, "PALICO:" + i + ":NAME", where + problem));
            if (Bytes.u32(p, Palicos.off(i) + Palicos.EXP_OFFSET + 4) != 0) {
                out.add(new Issue(Issue.Severity.WARNING, "PALICO:" + i + ":EXP", where + "EXP melebihi 32 bit."));
            }
        }
    }

    private static void checkQuests(byte[] p, NameTables n, List<Issue> out) {
        for (int i = 0; i < GUILD_QUEST_COUNT; i++) {
            if (GuildQuests.isEmpty(p, i)) continue;
            GuildQuests.Quest q = GuildQuests.read(p, i);
            String where = "Guild Quest " + (i + 1) + ": ";
            if (q.weaponBias >= n.gqWeaponBias.length || q.armorSeriesBias >= n.gqArmorSeriesBias.length || q.armorTypeBias >= n.gqArmorTypeBias.length) {
                out.add(new Issue(Issue.Severity.WARNING, "GQ:" + i + ":BIAS", where + "nilai bias di luar tabel."));
            }
            if (q.monsterA >= n.monsters.length || q.monsterB >= n.monsters.length) {
                out.add(new Issue(Issue.Severity.WARNING, "GQ:" + i + ":MONSTER", where + "ID monster di luar tabel."));
            }
            if (q.initialLevel > GuildQuests.LEVEL_MAX || q.currentLevel > GuildQuests.LEVEL_MAX) {
                out.add(new Issue(Issue.Severity.WARNING, "GQ:" + i + ":LEVEL", where + "level melebihi " + GuildQuests.LEVEL_MAX + "."));
            }
        }
    }

    /** Periksa hasil edit terhadap save asli. Aman dipanggil berulang; tidak mengubah argumen. */
    public static Report check(byte[] original, byte[] edited, NameTables n) {
        Report r = new Report();
        if (original.length != SAVE_SIZE || edited.length != SAVE_SIZE) {
            r.blocking.add(new Issue(Issue.Severity.ERROR, "SIZE", "Ukuran data tidak sesuai (" + SAVE_SIZE + " byte)."));
            return r;
        }
        Set<String> baseline = new HashSet<String>();
        for (Issue is : validate(original, n)) baseline.add(is.code);
        for (Issue is : validate(edited, n)) {
            if (baseline.contains(is.code)) {
                r.preexisting++;
            } else if (is.severity == Issue.Severity.ERROR) {
                r.blocking.add(is);
            } else {
                r.warnings.add(is);
            }
        }
        guard(original, edited, r);
        summarize(original, edited, r);
        return r;
    }

    private static boolean sameRange(byte[] a, byte[] b, int o, int len) {
        for (int i = 0; i < len; i++) if (a[o + i] != b[o + i]) return false;
        return true;
    }

    /** Byte di luar area yang boleh diedit tidak boleh berubah; di dalam Palico dan Guild Quest hanya medan yang dikenal. */
    private static void guard(byte[] a, byte[] b, Report r) {
        boolean[] allowed = new boolean[SAVE_SIZE];
        mark(allowed, 0, BASE); // header ditulis ulang oleh enkripsi
        mark(allowed, EQUIPPED_COPY, EQUIPPED_COUNT * EQUIP_SIZE);
        mark(allowed, ITEM_BOX, ITEM_COUNT * ITEM_SIZE);
        mark(allowed, EQUIP_BOX, EQUIP_COUNT * EQUIP_SIZE);
        for (int i = 0; i < PALICO_COUNT; i++) {
            int o = Palicos.off(i);
            mark(allowed, o, Palicos.NAME_BYTES);
            mark(allowed, o + Palicos.EXP_OFFSET, 8);
        }
        for (int i = 0; i < GUILD_QUEST_COUNT; i++) {
            int o = GUILD_QUEST + i * GUILD_QUEST_SIZE;
            mark(allowed, o, GuildQuests.OWNER_BYTES);
            mark(allowed, o + 0x25, 4);
            mark(allowed, o + 0x50, 1);
            mark(allowed, o + 0x128, 2);
        }
        int bad = 0, first = -1;
        for (int i = 0; i < SAVE_SIZE; i++) {
            if (!allowed[i] && a[i] != b[i]) {
                bad++;
                if (first < 0) first = i;
            }
        }
        if (bad > 0) {
            r.blocking.add(new Issue(Issue.Severity.ERROR, "GUARD:OUTSIDE",
                bad + " byte di luar area yang boleh diedit berubah (pertama di offset 0x" + Integer.toHexString(first) + "). Ekspor dibatalkan."));
        }
    }

    private static void mark(boolean[] allowed, int o, int len) {
        for (int i = 0; i < len; i++) allowed[o + i] = true;
    }

    private static void summarize(byte[] a, byte[] b, Report r) {
        for (int i = 0; i < ITEM_COUNT; i++) if (!sameRange(a, b, ITEM_BOX + i * ITEM_SIZE, ITEM_SIZE)) r.itemSlots++;
        for (int i = 0; i < EQUIP_COUNT; i++) if (!sameRange(a, b, EQUIP_BOX + i * EQUIP_SIZE, EQUIP_SIZE)) r.equipRecords++;
        for (int k = 0; k < EQUIPPED_COUNT; k++) if (!sameRange(a, b, EQUIPPED_COPY + k * EQUIP_SIZE, EQUIP_SIZE)) r.equippedCopies++;
        for (int i = 0; i < PALICO_COUNT; i++) if (!sameRange(a, b, Palicos.off(i), PALICO_SIZE)) r.palicos++;
        for (int i = 0; i < GUILD_QUEST_COUNT; i++) if (!sameRange(a, b, GUILD_QUEST + i * GUILD_QUEST_SIZE, GUILD_QUEST_SIZE)) r.quests++;
    }
}
