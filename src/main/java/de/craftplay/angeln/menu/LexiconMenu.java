package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.fish.Area;
import de.craftplay.angeln.player.PlayerData;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Übersicht aller Gebiete mit Fortschritt. */
public final class LexiconMenu extends Menu {
    public LexiconMenu(AngelnPlugin plugin, Player player) {
        super(plugin, player, 6, plugin.texts().get("menue.lexikon.titel"));
    }

    @Override
    protected void draw() {
        PlayerData data = plugin.players().get(player.getUniqueId());
        int slot = 0;
        int enteredTotal = 0;
        for (Area area : plugin.catalog().areas()) {
            int total = plugin.catalog().speciesIn(area).size();
            int entered = data.entered(plugin.catalog(), area);
            enteredTotal += entered;
            if (slot >= 45) continue;
            List<Component> lore = new ArrayList<>(plugin.texts().lines("menue.lexikon.gebiet", "anzahl", entered, "gesamt", total));
            if (data.claimed(area)) lore.add(plugin.texts().get("menue.lexikon.abgeholt"));
            else if (data.complete(plugin.catalog(), area)) lore.add(plugin.texts().get("menue.lexikon.bereit"));
            set(slot++, icon(material(area.icon(), Material.COD), plugin.texts().get("menue.lexikon.gebiet-name", "gebiet", area.name()), lore),
                    () -> new AreaMenu(plugin, player, area).open());
        }
        backButton(45, () -> new MainMenu(plugin, player).open());
        set(49, icon(Material.KNOWLEDGE_BOOK, plugin.texts().get("menue.lexikon.gesamt", "anzahl", enteredTotal,
                "gesamt", plugin.catalog().species().size()), plugin.texts().lines("menue.lexikon.anleitung")), null);
    }
}
