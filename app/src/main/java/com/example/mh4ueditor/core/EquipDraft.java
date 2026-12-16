package com.example.mh4ueditor.core;

/** Salinan kerja satu rekaman equipment untuk diedit UI; divalidasi dan ditulis oleh {@link Equipment#write}. */
public final class EquipDraft {
    public int type;
    public int id;
    /** Indeks jewel pada 3 slot dekorasi (0 = kosong). Flag "fixed" (bit 15) dikelola otomatis. */
    public final int[] slots = new int[3];
    // Hanya untuk Talisman (tipe 6):
    public int numSlots;
    public int skill1Id;
    public int skill1Amount;
    public int skill2Id;
    public int skill2Amount;

    public EquipDraft copy() {
        EquipDraft c = new EquipDraft();
        c.type = type; c.id = id;
        System.arraycopy(slots, 0, c.slots, 0, 3);
        c.numSlots = numSlots;
        c.skill1Id = skill1Id; c.skill1Amount = skill1Amount;
        c.skill2Id = skill2Id; c.skill2Amount = skill2Amount;
        return c;
    }
}
