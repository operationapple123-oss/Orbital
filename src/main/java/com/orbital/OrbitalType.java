package com.orbital;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum OrbitalType {
    BOSS("Boss Rod", false),
    NUKE("Nuke Rod", false),
    STAB("Stab Rod", false),
    RAILGUN("Railgun Rod", false),
    MAFIA("Mafia Rod", false),
    THORNS("Thorns Rod", false),
    WOLF("Wolf Rod", false),
    STASIS_ROD("Stasis Rod", false),
    NULL_ROD("Null Rod", false),
    STASIS("Stasis Totem", true),
    NULL("Null Totem", true),
    IMMORTALITY("Immortality Totem", true);

    public final String display;
    public final boolean totem;

    OrbitalType(String display, boolean totem) {
        this.display = display;
        this.totem = totem;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Accepts the "statis" spelling too. Returns null if unknown. */
    public static OrbitalType parse(String raw) {
        String id = raw.toLowerCase(Locale.ROOT).replace("statis", "stasis");
        for (OrbitalType type : values()) {
            if (type.id().equals(id)) return type;
        }
        return null;
    }

    public static List<String> ids(boolean rodsOnly) {
        return Arrays.stream(values()).filter(t -> !rodsOnly || !t.totem).map(OrbitalType::id).toList();
    }
}
