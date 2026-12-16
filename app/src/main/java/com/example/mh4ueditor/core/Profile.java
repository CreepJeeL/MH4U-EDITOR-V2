package com.example.mh4ueditor.core;

import static com.example.mh4ueditor.core.SaveLayout.PROFILE;

/** Profil hunter (hanya baca). */
public final class Profile {
    public final String name;
    public final long hunterRank;
    public final long hunterRankPoints;
    public final long funds;

    private Profile(String name, long hr, long hrp, long funds) {
        this.name = name;
        this.hunterRank = hr;
        this.hunterRankPoints = hrp;
        this.funds = funds;
    }

    public static Profile read(byte[] p) {
        return new Profile(Bytes.readName(p, PROFILE, 24), Bytes.u32(p, PROFILE + 44), Bytes.u32(p, PROFILE + 48), Bytes.u32(p, PROFILE + 52));
    }
}
