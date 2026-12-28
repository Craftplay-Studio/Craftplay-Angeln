package de.craftplay.angeln.game;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.item.Rods;
import de.craftplay.angeln.item.Upgrade;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/** Entscheidet bei jedem Biss zwischen Vanilla-Beute und eigenem Fisch. */
public final class FishingListener implements Listener {
    private final AngelnPlugin plugin;

    public FishingListener(AngelnPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        if (plugin.sessions().active(player)) {
            event.setCancelled(true);
            return;
        }
        if (!enabledFor(player)) return;
        EquipmentSlot hand = rodHand(player);
        if (hand == null) return;
        ItemStack rod = player.getInventory().getItem(hand);

        if (event.getState() == PlayerFishEvent.State.FISHING) {
            shortenWait(event.getHook(), plugin.rods().effect(rod, Upgrade.LOCKSTOFF));
        } else if (event.getState() == PlayerFishEvent.State.BITE) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            Location place = event.getHook().getLocation();
            boolean inRegion = plugin.regions().contains(plugin.settings().regions(), place);
            if (random.nextDouble() < (inRegion ? plugin.settings().regionVanillaShare() : plugin.settings().vanillaShare())) return;
            World world = place.getWorld();
            double luck = plugin.rods().effect(rod, Upgrade.KOEDER)
                    + rod.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA) * 0.05;
            boolean underground = place.getY() < 50 && place.getBlock().getLightFromSky() == 0;
            plugin.catalog().pick(place.getBlock().getBiome().getKey().toString(), underground, world.isDayTime(), luck, random)
                    .ifPresent(species -> {
                        event.setCancelled(true);
                        plugin.sessions().start(player, event.getHook(), hand, species);
                    });
        }
    }

    private boolean enabledFor(Player player) {
        World world = player.getWorld();
        return player.hasPermission("craftplayangeln.nutzen")
                && world.getEnvironment() != World.Environment.NETHER && world.getEnvironment() != World.Environment.THE_END
                && !plugin.settings().blockedWorlds().contains(world.getName());
    }

    private static EquipmentSlot rodHand(Player player) {
        if (Rods.isRod(player.getInventory().getItemInMainHand())) return EquipmentSlot.HAND;
        return Rods.isRod(player.getInventory().getItemInOffHand()) ? EquipmentSlot.OFF_HAND : null;
    }

    private static void shortenWait(FishHook hook, double effect) {
        double factor = Math.max(0.2, 1 - effect);
        int min = (int) Math.max(1, hook.getMinWaitTime() * factor);
        hook.setWaitTime(min, (int) Math.max(min, hook.getMaxWaitTime() * factor));
    }

    /** Linksklicks steuern das Minispiel. Ein Rechtsklick würde sonst die Schnur einholen. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (!plugin.sessions().active(event.getPlayer())) return;
        if (event.getAction().isRightClick()) {
            plugin.sessions().rightClick(event.getPlayer());
            if (Rods.isRod(event.getItem())) event.setUseItemInHand(Event.Result.DENY);
        } else if (event.getAction().isLeftClick()) {
            event.setCancelled(true);
            plugin.sessions().click(event.getPlayer());
        }
    }

    /** Fängt Klicks ab, für die der Server kein Interact-Ereignis auslöst, etwa wenn der Schwimmer im Blick ist. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwing(PlayerArmSwingEvent event) {
        if (event.getHand() == EquipmentSlot.HAND) plugin.sessions().click(event.getPlayer());
    }

    /** Schwimmt ein Tier vor dem Spieler, zählt der Klick trotzdem für das Minispiel. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (!plugin.sessions().active(event.getPlayer())) return;
        event.setCancelled(true);
        plugin.sessions().click(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.players().get(event.getPlayer().getUniqueId());
        plugin.contests().join(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.sessions().cancel(event.getPlayer());
        plugin.contests().quit(event.getPlayer());
        plugin.players().unload(event.getPlayer().getUniqueId());
    }
}
