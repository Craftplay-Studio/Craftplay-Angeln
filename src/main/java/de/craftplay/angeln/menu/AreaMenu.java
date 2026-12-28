package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Texts;
import de.craftplay.angeln.fish.Area;
import de.craftplay.angeln.fish.Species;
import de.craftplay.angeln.player.Lexicon;
import de.craftplay.angeln.player.PlayerData;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Alle Arten eines Gebiets samt eigenem Rekord und Belohnung. */
public final class AreaMenu extends Menu {
    private static final int PAGE = 45;
    private final Area area;
    private int page;

    public AreaMenu(AngelnPlugin plugin, Player player, Area area) {
        super(plugin, player, 6, plugin.texts().get("menue.gebiet.titel", "gebiet", area.name()));
        this.area = area;
    }

    @Override
    protected void draw() {
        List<Species> species = plugin.catalog().speciesIn(area);
        PlayerData data = plugin.players().get(player.getUniqueId());
        for (int i = 0; i < PAGE && page * PAGE + i < species.size(); i++) drawSpecies(i, species.get(page * PAGE + i), data);

        backButton(45, () -> new LexiconMenu(plugin, player).open());
        if (page > 0) set(47, icon(Material.SPECTRAL_ARROW, plugin.texts().get("menue.seite-zurueck"), List.of()), () -> turn(-1));
        if ((page + 1) * PAGE < species.size()) {
            set(51, icon(Material.SPECTRAL_ARROW, plugin.texts().get("menue.seite-weiter"), List.of()), () -> turn(1));
        }
        String state = data.claimed(area) ? "abgeholt" : data.complete(plugin.catalog(), area) ? "bereit" : "offen";
        List<Component> lore = new ArrayList<>(plugin.texts().lines("menue.gebiet.belohnung.text",
                "geld", plugin.economy().format(area.reward().money()), "erfahrung", area.reward().experience(),
                "anzahl", data.entered(plugin.catalog(), area), "gesamt", species.size()));
        lore.add(plugin.texts().get("menue.gebiet.belohnung." + state));
        set(49, icon(state.equals("bereit") ? Material.CHEST_MINECART : Material.CHEST,
                plugin.texts().get("menue.gebiet.belohnung.name"), lore), state.equals("bereit") ? () -> {
            plugin.lexicon().claim(player, area);
            redraw();
        } : null);
    }

    private void turn(int by) {
        page += by;
        redraw();
    }

    private void drawSpecies(int slot, Species species, PlayerData data) {
        PlayerData.Entry entry = data.entry(species.id());
        boolean known = entry.entered() || entry.count() > 0;
        Object[] values = {"seltenheit", plugin.items().rarity(species.rarity()),
                "zeit", plugin.texts().get("zeit." + species.time().name().toLowerCase(Locale.ROOT)),
                "min", Texts.cm(species.minCm()), "max", Texts.cm(species.maxCm()),
                "preis", plugin.economy().format(species.price() * plugin.settings().priceFactor()),
                "anzahl", entry.count(), "cm", Texts.cm(entry.cm()), "kg", Texts.kg(entry.kg()), "sterne", Texts.stars(entry.stars())};
        String key = "menue.gebiet." + (entry.entered() ? "eingetragen" : known ? "gefangen" : "unbekannt");
        List<Component> lore = new ArrayList<>(plugin.texts().lines(key, values));
        boolean canEnter = !entry.entered() && plugin.lexicon().find(player, species) >= 0;
        if (canEnter) lore.add(plugin.texts().get("menue.gebiet.eintragen"));

        ItemStack icon = icon(entry.entered() ? Material.COD : known ? Material.PAPER : Material.GRAY_DYE,
                known ? plugin.items().name(species) : plugin.texts().get("menue.gebiet.unbekannt-name"), lore);
        icon.editMeta(meta -> {
            if (entry.entered()) meta.setItemModel(NamespacedKey.fromString(species.model()));
            if (canEnter) meta.setEnchantmentGlintOverride(true);
        });
        set(slot, icon, canEnter ? () -> {
            int found = plugin.lexicon().find(player, species);
            if (found >= 0) plugin.lexicon().enter(player, found);
            redraw();
        } : null);
    }
}
