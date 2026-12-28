package de.craftplay.angeln.item;

import org.bukkit.Material;

import java.util.Locale;

/** Verbesserungen, die auf der Angel selbst gespeichert werden. */
public enum Upgrade {
    SCHNUR(Material.STRING), ROLLE(Material.IRON_NUGGET), GRIFF(Material.STICK),
    KOEDER(Material.SPIDER_EYE), HAKEN(Material.TRIPWIRE_HOOK), LOCKSTOFF(Material.GLOW_INK_SAC);

    private final Material icon;

    Upgrade(Material icon) {
        this.icon = icon;
    }

    public Material icon() {
        return icon;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
