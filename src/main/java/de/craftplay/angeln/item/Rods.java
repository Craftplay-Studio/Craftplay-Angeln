package de.craftplay.angeln.item;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.game.TensionGame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Liest und schreibt die Upgrade-Stufen einer Angel. */
public final class Rods {
    /** Kennzeichnet eigene Zeilen in der Beschreibung, damit fremde Zeilen erhalten bleiben. */
    private static final String MARK = "⚓ ";
    private final AngelnPlugin plugin;

    public Rods(AngelnPlugin plugin) {
        this.plugin = plugin;
    }

    public static boolean isRod(ItemStack item) {
        return item != null && item.getType() == Material.FISHING_ROD;
    }

    private NamespacedKey key(Upgrade upgrade) {
        return new NamespacedKey(plugin, "upgrade_" + upgrade.id());
    }

    public int level(ItemStack rod, Upgrade upgrade) {
        if (!isRod(rod)) return 0;
        int level = rod.getPersistentDataContainer().getOrDefault(key(upgrade), PersistentDataType.INTEGER, 0);
        return Math.clamp(level, 0, plugin.settings().upgrades().get(upgrade).maxLevel());
    }

    public double effect(ItemStack rod, Upgrade upgrade) {
        return level(rod, upgrade) * plugin.settings().upgrades().get(upgrade).effect();
    }

    public TensionGame.Bonus gameBonus(ItemStack rod) {
        return new TensionGame.Bonus(effect(rod, Upgrade.SCHNUR), effect(rod, Upgrade.ROLLE), effect(rod, Upgrade.GRIFF));
    }

    public void setLevel(ItemStack rod, Upgrade upgrade, int level) {
        rod.editPersistentDataContainer(data -> data.set(key(upgrade), PersistentDataType.INTEGER, level));
        rod.editMeta(meta -> {
            List<Component> lore = new ArrayList<>();
            if (meta.lore() != null) {
                for (Component line : meta.lore()) {
                    if (!PlainTextComponentSerializer.plainText().serialize(line).startsWith(MARK)) lore.add(line);
                }
            }
            for (Upgrade u : Upgrade.values()) {
                int current = u == upgrade ? level : level(rod, u);
                if (current > 0) {
                    lore.add(plugin.texts().get("angel.zeile", "marke", MARK,
                            "upgrade", plugin.texts().get("upgrade." + u.id() + ".name"), "stufe", current));
                }
            }
            meta.lore(lore);
        });
    }
}
