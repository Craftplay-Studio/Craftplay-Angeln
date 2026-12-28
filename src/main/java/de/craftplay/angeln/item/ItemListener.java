package de.craftplay.angeln.item;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Texts;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.Rarity;
import io.papermc.paper.event.player.PlayerItemFrameChangeEvent;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Container;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Dolphin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Optional;

/**
 * Kochen, Ausstellen und Schutz: Eigene Fische dürfen nie als Kabeljau oder Lachs in Rezepten, beim Handel oder
 * als Tierfutter verschwinden. Vanilla-Fische fasst diese Klasse nicht an.
 */
public final class ItemListener implements Listener {
    private final AngelnPlugin plugin;

    public ItemListener(AngelnPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isOurs(ItemStack item) {
        return plugin.items().isFish(item) || plugin.items().isMeal(item);
    }

    private boolean containsOurs(ItemStack[] items) {
        for (ItemStack item : items) if (isOurs(item)) return true;
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (containsOurs(event.getInventory().getMatrix())) event.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCraft(CraftItemEvent event) {
        if (containsOurs(event.getInventory().getMatrix())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState(false) instanceof Container crafter
                && containsOurs(crafter.getInventory().getContents())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTrade(PlayerPurchaseEvent event) {
        Inventory top = event.getPlayer().getOpenInventory().getTopInventory();
        if (top instanceof MerchantInventory && (isOurs(top.getItem(0)) || isOurs(top.getItem(1)))) {
            event.setCancelled(true);
            plugin.texts().send(event.getPlayer(), "schutz.handel");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFeed(PlayerInteractEntityEvent event) {
        if ((event.getRightClicked() instanceof Animals || event.getRightClicked() instanceof Dolphin)
                && isOurs(event.getPlayer().getInventory().getItem(event.getHand()))) event.setCancelled(true);
    }

    /** Gilt für Ofen, Räucherofen und Lagerfeuer; Hitze und Dauer kommen vom Vanilla-Rezept. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCook(BlockCookEvent event) {
        if (!plugin.items().isFish(event.getSource())) return;
        plugin.items().read(event.getSource()).ifPresentOrElse(
                fish -> event.setResult(plugin.items().cook(fish)), () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (plugin.items().isFish(event.getItem())) {
            event.setCancelled(true);
            plugin.texts().send(player, "schutz.roh");
            return;
        }
        Optional<Rarity> rarity = plugin.items().readMeal(event.getItem());
        if (rarity.isEmpty() || rarity.get().meal().effect().isEmpty()) return;
        Rarity.Meal meal = rarity.get().meal();
        NamespacedKey key = NamespacedKey.fromString(meal.effect());
        PotionEffectType type = key == null ? null : Registry.MOB_EFFECT.get(key);
        if (type == null) {
            plugin.getLogger().warning("Unbekannter Effekt in der config.yml: " + meal.effect());
            return;
        }
        player.addPotionEffect(new PotionEffect(type, meal.seconds() * 20, meal.strength() - 1));
    }

    @EventHandler(ignoreCancelled = true)
    public void onFrame(PlayerItemFrameChangeEvent event) {
        Optional<Catch> found = plugin.items().read(event.getItemStack());
        if (found.isEmpty()) return;
        Catch fish = found.get();
        Player player = event.getPlayer();
        switch (event.getAction()) {
            case PLACE -> plugin.texts().send(player, "ausstellen.platziert", "fang", plugin.items().title(fish));
            case ROTATE -> {
                if (!player.isSneaking()) return;
                event.setCancelled(true);
                String angler = plugin.getServer().getOfflinePlayer(fish.angler()).getName();
                plugin.texts().send(player, "ausstellen.info", "fang", plugin.items().title(fish),
                        "kg", Texts.kg(fish.kg()), "seltenheit", plugin.items().rarity(fish.species().rarity()),
                        "angler", angler == null ? "?" : angler);
            }
            default -> {
            }
        }
    }
}
