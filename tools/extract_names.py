#!/usr/bin/env python3
"""Ekstrak tabel nama dari source mh4edit 1.0.2 (MIT, (c) 2025 Rokumaehn) ke app/src/main/assets/names/.

Pemakaian:  python3 tools/extract_names.py <folder mh4edit-1.0.2> [folder keluaran]
Satu nama per baris; nomor baris (mulai 0) = ID di game. File dihasilkan ulang secara deterministik.
"""
import re
import sys
from pathlib import Path

EQUIP_ARRAYS = {  # tipe equipment -> nama array di MonHunEquipStatic.cs (urutan sama dengan MonHunEquip.IDString)
    1: "allEqpChest", 2: "allEqpArms", 3: "allEqpWaist", 4: "allEqpLegs", 5: "allEqpHeads",
    6: "allEqpTalisman", 7: "allEqpGreatsword", 8: "allEqpSns", 9: "allEqpHammer", 10: "allEqpLance",
    11: "allEqpLbg", 12: "allEqpHbg", 13: "allEqpLongswods", 14: "allEqpSwitchAxe", 15: "allEqpGunlance",
    16: "allEqpBow", 17: "allEqpDualblade", 18: "allEqpHuntinghorn", 19: "allEqpInsectglaive",
    20: "allEqpChargeblade",
}
STRING = re.compile(r'"((?:[^"\\]|\\.)*)"')


def unescape(s):
    out, i = [], 0
    while i < len(s):
        if s[i] == "\\":
            nxt = s[i + 1]
            if nxt not in ('"', "\\"):
                raise SystemExit("escape tak dikenal: \\%s dalam %r" % (nxt, s))
            out.append(nxt)
            i += 2
        else:
            out.append(s[i])
            i += 1
    return "".join(out)


def string_array(src, name):
    m = re.search(r"public static string\[\] " + name + r"\s*=\s*\{(.*?)\};", src, re.S)
    if not m:
        raise SystemExit("array tidak ditemukan: " + name)
    # buang komentar // agar tidak ikut terbaca
    body = re.sub(r"//[^\n]*", "", m.group(1))
    return [unescape(x) for x in STRING.findall(body)]


def value_list(src, name):
    m = re.search(name + r"\s*\{get; set;\} = new\(\)\s*\{(.*?)\};", src, re.S)
    if not m:
        raise SystemExit("daftar tidak ditemukan: " + name)
    pairs = re.findall(r'new \(0x([0-9A-Fa-f]+), "((?:[^"\\]|\\.)*)"\)', m.group(1))
    values = [int(v, 16) for v, _ in pairs]
    if values != list(range(len(values))):
        raise SystemExit("nilai %s tidak berurutan dari 0: %s" % (name, values))
    return [unescape(n) for _, n in pairs]


def write(path, lines):
    for ln in lines:
        if "\n" in ln or "\r" in ln or "\t" in ln:
            raise SystemExit("karakter kontrol dalam nama: %r" % ln)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    root = Path(sys.argv[1])
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parent.parent / "app/src/main/assets/names"
    out.mkdir(parents=True, exist_ok=True)
    equip = (root / "MonHunEquipStatic.cs").read_text(encoding="utf-8-sig")
    gq = (root / "GuildQuestStatic.cs").read_text(encoding="utf-8-sig")

    for t, arr in EQUIP_ARRAYS.items():
        write(out / ("equip_%d.txt" % t), string_array(equip, arr))
    write(out / "jewels.txt", string_array(equip, "allJewels"))
    write(out / "skills.txt", string_array(equip, "allSkills"))
    write(out / "monsters.txt", string_array(gq, "allMonsters"))
    write(out / "gq_weapon_bias.txt", value_list(gq, "WeaponBiasValues"))
    write(out / "gq_armor_series_bias.txt", value_list(gq, "ArmorSeriesBiasValues"))
    write(out / "gq_armor_type_bias.txt", value_list(gq, "ArmorTypeBiasValues"))
    for p in sorted(out.glob("*.txt")):
        print("%-28s %5d baris" % (p.name, len(p.read_text(encoding="utf-8").splitlines())))


if __name__ == "__main__":
    main()
