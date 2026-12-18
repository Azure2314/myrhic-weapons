package com.elementalmythics.weapon;

import java.util.Locale;

public enum WeaponType {
    FROST_MOURNE("frostmourne", "Frostmourne"),
    INFERNAL_AXE("infernal_axe", "Infernal Axe"),
    FROST_MACE("frost_mace", "Frost Mace");

    private final String id;
    private final String displayName;

    WeaponType(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }

    public static WeaponType fromId(String id) {
        if (id == null) return null;
        String normalized = id.toLowerCase(Locale.ROOT).replace('-', '_');
        for (WeaponType type : values()) {
            if (type.id.equals(normalized) || type.name().toLowerCase(Locale.ROOT).equals(normalized)) return type;
        }
        if (normalized.equals("sword")) return FROST_MOURNE;
        if (normalized.equals("axe")) return INFERNAL_AXE;
        if (normalized.equals("mace")) return FROST_MACE;
        return null;
    }
}
