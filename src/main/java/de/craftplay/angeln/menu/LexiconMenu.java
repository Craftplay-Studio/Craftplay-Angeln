package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Graphics;
import de.craftplay.angeln.Texts;
import de.craftplay.angeln.fish.Catalog;
import de.craftplay.angeln.fish.Species;
import de.craftplay.angeln.player.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Alle Fischarten auf mehreren Seiten, dazu Fortschritt und Belohnungen. */
public final class LexiconMenu extends Menu {
    private static final int PAGE = 45;
    private static final int BIOMES_PER_LINE = 3;
    private int page;

    public LexiconMenu(AngelnPlugin plugin, Player player) {
        super(plugin, player, Graphics.Background.LIST, plugin.texts().get("menue.lexikon.titel"));
    }

    @Override
    protected void draw() {
        List<Species> species = plugin.catalog().species().stream()
                .sorted(Comparator.comparingInt((Species s) -> s.rarity().rank()).thenComparing(Species::name)).toList();
        plugin.lexicon().enterCaught(player);
        PlayerData data = plugin.players().get(player.getUniqueId());
        for (int i = 0; i < PAGE && page * PAGE + i < species.size(); i++) drawSpecies(i, species.get(page * PAGE + i), data);

        navigation(() -> new MainMenu(plugin, player).open());
        if (page > 0) set(48, icon("vorherige", Material.SPECTRAL_ARROW, plugin.texts().get("menue.seite-zurueck"), List.of()), () -> turn(-1));
        if ((page + 1) * PAGE < species.size()) {
            set(50, icon("naechste", Material.SPECTRAL_ARROW, plugin.texts().get("menue.seite-weiter"), List.of()), () -> turn(1));
        }
        drawProgress(data, species.size());
    }

    private void turn(int by) {
        page += by;
        redraw();
    }

    private void drawProgress(PlayerData data, int total) {
        List<Component> lore = new ArrayList<>();
        plugin.settings().rewards().forEach((percent, reward) -> {
            String state = data.claimed(percent) ? "abgeholt" : data.reached(plugin.catalog(), percent) ? "bereit" : "offen";
            lore.add(plugin.texts().get("menue.lexikon.fortschritt." + state, "prozent", percent,
                    "geld", plugin.economy().format(reward.money()), "erfahrung", reward.experience()));
        });
        boolean ready = plugin.lexicon().readyReward(data) > 0;
        set(49, icon(ready ? "belohnung" : "fortschritt", ready ? Material.CHEST_MINECART : Material.CHEST, plugin.texts().get("menue.lexikon.fortschritt.name",
                "anzahl", data.entered(plugin.catalog()), "gesamt", total), lore), ready ? () -> {
            plugin.lexicon().claimNext(player);
            redraw();
        } : null);
    }

    private void drawSpecies(int slot, Species species, PlayerData data) {
        PlayerData.Entry entry = data.entry(species.id());
        boolean known = entry.entered() || entry.count() > 0;
        Object[] values = {"seltenheit", plugin.items().rarity(species.rarity()),
                "zeit", plugin.texts().get("zeit." + species.time().name().toLowerCase(Locale.ROOT)),
                "min", Texts.cm(species.minCm()), "max", Texts.cm(species.maxCm()),
                "preis", plugin.economy().format(species.price() * plugin.settings().priceFactor()),
                "anzahl", entry.count(), "cm", Texts.cm(entry.cm()), "kg", Texts.kg(entry.kg()), "sterne", Texts.stars(entry.stars())};
        String key = "menue.lexikon." + (entry.entered() ? "eingetragen" : known ? "gefangen" : "unbekannt");
        List<Component> lore = new ArrayList<>(plugin.texts().lines(key, values));
        lore.addAll(biomes(species));
        boolean canEnter = !entry.entered() && plugin.lexicon().find(player, species) >= 0;
        if (canEnter) lore.add(plugin.texts().get(plugin.lexicon().consumes() ? "menue.lexikon.eintragen" : "menue.lexikon.eintragen-behalten"));

        ItemStack icon = icon(known ? "gefangen" : "unbekannt", entry.entered() ? Material.COD : known ? Material.PAPER : Material.GRAY_DYE,
                known ? plugin.items().name(species) : plugin.texts().get("menue.lexikon.unbekannt-name"), lore);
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

    /** Biomnamen übersetzt der Client selbst in die Sprache des Spielers. */
    private List<Component> biomes(Species species) {
        List<Component> lines = new ArrayList<>();
        lines.add(plugin.texts().get("menue.lexikon.biome"));
        List<String> names = species.biomes().stream().sorted().toList();
        for (int start = 0; start < names.size(); start += BIOMES_PER_LINE) {
            Component line = Component.text(" ", NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false);
            for (int i = start; i < Math.min(start + BIOMES_PER_LINE, names.size()); i++) {
                line = line.append(biome(names.get(i)));
                if (i + 1 < names.size()) line = line.append(Component.text(", "));
            }
            lines.add(line);
        }
        return lines;
    }

    private Component biome(String key) {
        if (key.equals(Catalog.UNDERGROUND)) return plugin.texts().get("menue.lexikon.unterirdisch");
        String full = key.contains(":") ? key : "minecraft:" + key;
        return Component.translatable("biome." + full.replace(':', '.').replace('/', '.'));
    }
}
