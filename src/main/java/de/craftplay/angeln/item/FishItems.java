package de.craftplay.angeln.item;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Texts;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.CatchRoller;
import de.craftplay.angeln.fish.Rarity;
import de.craftplay.angeln.fish.Species;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.FoodComponent;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.persistence.PersistentDataType;

import java.util.Optional;
import java.util.UUID;

/**
 * Erstellt und erkennt Fisch-Items. Eigene Fische basieren auf Kabeljau oder Lachs, damit Ofen, Räucherofen und
 * Lagerfeuer sie annehmen; das Aussehen kommt aus dem item_model.
 */
public final class FishItems {
    private final AngelnPlugin plugin;
    private final NamespacedKey speciesKey;
    private final NamespacedKey cmKey;
    private final NamespacedKey kgKey;
    private final NamespacedKey starsKey;
    private final NamespacedKey anglerKey;
    private final NamespacedKey mealKey;

    public FishItems(AngelnPlugin plugin) {
        this.plugin = plugin;
        speciesKey = new NamespacedKey(plugin, "art");
        cmKey = new NamespacedKey(plugin, "cm");
        kgKey = new NamespacedKey(plugin, "kg");
        starsKey = new NamespacedKey(plugin, "sterne");
        anglerKey = new NamespacedKey(plugin, "angler");
        mealKey = new NamespacedKey(plugin, "gericht");
    }

    public double price(Catch fish) {
        return CatchRoller.price(fish, plugin.settings().priceFactor(), plugin.settings().starFactors());
    }

    /** Kurzform wie „Goldforelle, 62 cm, ★★★“. */
    public Component title(Catch fish) {
        return plugin.texts().get("item.name", "fisch", name(fish.species()),
                "cm", Texts.cm(fish.cm()), "sterne", Texts.stars(fish.stars()));
    }

    public Component name(Species species) {
        return Component.text(species.name(), species.rarity().color());
    }

    public Component rarity(Rarity rarity) {
        return Component.text(rarity.name(), rarity.color());
    }

    public ItemStack create(Catch fish) {
        Species species = fish.species();
        ItemStack item = ItemStack.of(isSalmon(species) ? Material.SALMON : Material.COD);
        OfflinePlayer angler = Bukkit.getOfflinePlayer(fish.angler());
        item.editMeta(meta -> {
            meta.displayName(title(fish));
            meta.lore(plugin.texts().lines("item.beschreibung", "seltenheit", rarity(species.rarity()),
                    "gebiet", species.area().name(), "kg", Texts.kg(fish.kg()),
                    "wert", plugin.economy().format(price(fish)),
                    "angler", angler.getName() == null ? "?" : angler.getName()));
            meta.setItemModel(NamespacedKey.fromString(species.model()));
            meta.setMaxStackSize(1);
        });
        item.editPersistentDataContainer(data -> {
            data.set(speciesKey, PersistentDataType.STRING, species.id());
            data.set(cmKey, PersistentDataType.DOUBLE, fish.cm());
            data.set(kgKey, PersistentDataType.DOUBLE, fish.kg());
            data.set(starsKey, PersistentDataType.INTEGER, fish.stars());
            data.set(anglerKey, PersistentDataType.STRING, fish.angler().toString());
        });
        return item;
    }

    private static boolean isSalmon(Species species) {
        return species.model().equals("salmon") || species.model().equals("minecraft:salmon");
    }

    /** Gehört das Item zu diesem Plugin (roher Fisch), auch wenn die Art nicht mehr existiert? */
    public boolean isFish(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(speciesKey);
    }

    public boolean isMeal(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(mealKey);
    }

    /** Leer, wenn es kein eigener Fisch ist oder die Art aus der fische.yml entfernt wurde. */
    public Optional<Catch> read(ItemStack item) {
        if (!isFish(item)) return Optional.empty();
        PersistentDataContainerView data = item.getPersistentDataContainer();
        Species species = plugin.catalog().species(data.get(speciesKey, PersistentDataType.STRING));
        Double cm = data.get(cmKey, PersistentDataType.DOUBLE);
        Double kg = data.get(kgKey, PersistentDataType.DOUBLE);
        Integer stars = data.get(starsKey, PersistentDataType.INTEGER);
        String angler = data.get(anglerKey, PersistentDataType.STRING);
        if (species == null || cm == null || kg == null || stars == null || angler == null) return Optional.empty();
        return Optional.of(new Catch(species, cm, kg, Math.clamp(stars, 1, CatchRoller.MAX_STARS), UUID.fromString(angler)));
    }

    public ItemStack cook(Catch fish) {
        Species species = fish.species();
        Rarity.Meal meal = species.rarity().meal();
        ItemStack item = ItemStack.of(isSalmon(species) ? Material.COOKED_SALMON : Material.COOKED_COD);
        item.editMeta(meta -> {
            meta.displayName(plugin.texts().get("gericht.name", "fisch", name(species), "sterne", Texts.stars(fish.stars())));
            meta.lore(plugin.texts().lines("gericht.beschreibung", "seltenheit", rarity(species.rarity())));
            FoodComponent food = meta.getFood();
            food.setNutrition(meal.nutrition());
            food.setSaturation(meal.saturation() + fish.stars() - 1);
            meta.setFood(food);
        });
        item.editPersistentDataContainer(data -> data.set(mealKey, PersistentDataType.STRING, species.rarity().id()));
        return item;
    }

    public Optional<Rarity> readMeal(ItemStack item) {
        if (!isMeal(item)) return Optional.empty();
        return Optional.ofNullable(plugin.catalog().rarity(item.getPersistentDataContainer().get(mealKey, PersistentDataType.STRING)));
    }
}
