package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Grundlage aller Menüs. Items darin sind reine Anzeige; jeder Klick wird abgebrochen. */
public abstract class Menu implements InventoryHolder {
    protected final AngelnPlugin plugin;
    protected final Player player;
    private final Inventory inventory;
    private final Map<Integer, Runnable> actions = new HashMap<>();

    protected Menu(AngelnPlugin plugin, Player player, int rows, Component title) {
        this.plugin = plugin;
        this.player = player;
        this.inventory = plugin.getServer().createInventory(this, rows * 9, title);
    }

    /** Baut den Inhalt mit {@link #set} auf. */
    protected abstract void draw();

    public final void open() {
        redraw();
        player.openInventory(inventory);
    }

    protected final void redraw() {
        inventory.clear();
        actions.clear();
        draw();
    }

    protected final void set(int slot, ItemStack icon, Runnable action) {
        inventory.setItem(slot, icon);
        if (action != null) actions.put(slot, action);
    }

    final void click(int slot) {
        Runnable action = actions.get(slot);
        if (action != null) action.run();
    }

    protected final void backButton(int slot, Runnable action) {
        set(slot, icon(Material.ARROW, plugin.texts().get("menue.zurueck"), List.of()), action);
    }

    protected static ItemStack icon(Material material, Component name, List<Component> lore) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        });
        return item;
    }

    protected static Material material(String key, Material fallback) {
        NamespacedKey parsed = NamespacedKey.fromString(key);
        Material material = parsed == null ? null : Registry.MATERIAL.get(parsed);
        return material == null || !material.isItem() || material.isAir() ? fallback : material;
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }
}
