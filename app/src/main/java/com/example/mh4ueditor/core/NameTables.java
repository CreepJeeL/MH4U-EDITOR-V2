package com.example.mh4ueditor.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Tabel nama (indeks = ID di game). Sumber: assets/itemlist.txt dan assets/names/*.txt (diekstrak dari mh4edit). */
public final class NameTables {
    /** Membaca baris teks UTF-8 dari sebuah aset/berkas. Diimplementasikan oleh Android (AssetManager) dan tes. */
    public interface LineSource {
        List<String> readLines(String path) throws IOException;
    }

    public static final int TYPE_COUNT = 21; // 0 = kosong, 1..20 = jenis equipment
    public static final String[] TYPE_NAMES = {
        "(kosong)", "Chest", "Arms", "Waist", "Legs", "Head", "Talisman",
        "Great Sword", "Sword and Shield", "Hammer", "Lance", "Light Bowgun", "Heavy Bowgun", "Longsword",
        "Switch Axe", "Gunlance", "Bow", "Dual Blades", "Hunting Horn", "Insect Glaive", "Charge Blade"
    };
    private static final String[] RELIC_MARKS = {"(red)", "(yellow)", "(green)", "(blue)", "(purple)"};

    public final String[] items;
    public final String[] jewels;
    public final String[] skills;
    public final String[] monsters;
    public final String[] gqWeaponBias;
    public final String[] gqArmorSeriesBias;
    public final String[] gqArmorTypeBias;
    private final String[][] equip;

    private NameTables(String[] items, String[][] equip, String[] jewels, String[] skills, String[] monsters,
                       String[] w, String[] s, String[] t) {
        this.items = items;
        this.equip = equip;
        this.jewels = jewels;
        this.skills = skills;
        this.monsters = monsters;
        this.gqWeaponBias = w;
        this.gqArmorSeriesBias = s;
        this.gqArmorTypeBias = t;
    }

    public static NameTables load(LineSource src) throws IOException {
        String[][] equip = new String[TYPE_COUNT][];
        equip[0] = new String[0];
        for (int t = 1; t < TYPE_COUNT; t++) equip[t] = toArray(src.readLines("names/equip_" + t + ".txt"));
        return new NameTables(
            parseItems(src.readLines("itemlist.txt")), equip,
            toArray(src.readLines("names/jewels.txt")), toArray(src.readLines("names/skills.txt")),
            toArray(src.readLines("names/monsters.txt")),
            toArray(src.readLines("names/gq_weapon_bias.txt")),
            toArray(src.readLines("names/gq_armor_series_bias.txt")),
            toArray(src.readLines("names/gq_armor_type_bias.txt")));
    }

    /** Format itemlist.txt: {@code "id"<TAB>"nama"}; ID = urutan baris (sama seperti mh4edit). */
    static String[] parseItems(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String line : lines) {
            String[] parts = line.split("\t", -1);
            if (parts.length == 2) out.add(unquote(parts[1]));
        }
        return out.toArray(new String[0]);
    }

    private static String unquote(String s) {
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') return s.substring(1, s.length() - 1);
        return s;
    }

    private static String[] toArray(List<String> lines) { return lines.toArray(new String[0]); }

    public String[] equipNames(int type) {
        if (type < 1 || type >= TYPE_COUNT) return new String[0];
        return equip[type];
    }

    public static String typeName(int type) {
        return type >= 0 && type < TYPE_COUNT ? TYPE_NAMES[type] : "Tipe " + type;
    }

    public String itemName(int id) { return id >= 0 && id < items.length ? items[id] : "<UNDEF>"; }

    public String equipName(int type, int id) {
        String[] a = equipNames(type);
        return id >= 0 && id < a.length ? a[id] : "<ID " + id + ">";
    }

    public String jewelName(int idx) { return idx >= 0 && idx < jewels.length ? jewels[idx] : "<jewel " + idx + ">"; }

    public String skillName(int idx) { return idx >= 0 && idx < skills.length ? skills[idx] : "<skill " + idx + ">"; }

    public String monsterName(int idx) { return idx >= 0 && idx < monsters.length ? idx + ": " + monsters[idx] : idx + ": <?>"; }

    /**
     * Entri placeholder pada tabel (ID yang tidak terpakai di game): "dummy", "dummy706", "DUMMY". Tidak ada
     * equipment/item asli yang bernama demikian, sehingga ID seperti itu tidak boleh dibuat atau dipilih.
     */
    public static boolean isPlaceholderName(String name) {
        if (name == null) return false;
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (!n.startsWith("dummy")) return false;
        for (int i = 5; i < n.length(); i++) {
            if (n.charAt(i) < '0' || n.charAt(i) > '9') return false;
        }
        return true;
    }

    /** Senjata relic/kustom ditandai warna di namanya, sama seperti MonHunWeapon.IsRelic di mh4edit. */
    public static boolean isRelicName(String name) {
        for (String mark : RELIC_MARKS) if (name.contains(mark)) return true;
        return false;
    }
}
