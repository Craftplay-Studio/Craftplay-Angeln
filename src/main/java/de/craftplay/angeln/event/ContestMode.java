package de.craftplay.angeln.event;

import java.util.Locale;

/** Wonach ein Angel-Event gewertet wird. */
public enum ContestMode {
    /** Größte Länge aller Fische zusammen. */
    GESAMTLAENGE,
    /** Kleinste Länge aller Fische zusammen, ab einer Mindestzahl an Fängen. */
    KUERZESTE,
    /** Seltenster einzelner Fisch. */
    SELTENSTER,
    /** Größte Anzahl an Fischen. */
    MEISTE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** @return die Event-Art oder {@code null} */
    public static ContestMode byId(String id) {
        for (ContestMode mode : values()) {
            if (mode.id().equalsIgnoreCase(id)) return mode;
        }
        return null;
    }
}
