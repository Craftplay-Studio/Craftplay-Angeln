package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Graphics;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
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
    /** Dieser Spieler sieht die Bilder aus dem Resourcepack. */
    protected final boolean graphic;
    private final Inventory inventory;
    private final Map<Integer, Runnable> actions = new HashMap<>();

    protected Menu(AngelnPlugin plugin, Player player, Graphics.Background background, Component title) {
        this.plugin = plugin;
        this.player = player;
        this.graphic = Graphics.shownTo(player, plugin.settings().graphics());
        this.inventory = plugin.getServer().createInventory(this, 54, Graphics.title(graphic, background, title));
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

    /** Zurück unten links, Schließen unten rechts. */
    protected final void navigation(Runnable back) {
        if (back != null) set(45, icon("zurueck", Material.ARROW, plugin.texts().get("menue.zurueck"), List.of()), back);
        set(53, icon("schliessen", Material.BARRIER, plugin.texts().get("menue.schliessen"), List.of()), player::closeInventory);
    }

    /**
     * @param model    Bild aus dem Resourcepack
     * @param material erscheint ohne Resourcepack
     */
    protected final ItemStack icon(String model, Material material, Component name, List<Component> lore) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        });
        if (graphic) Graphics.applyModel(item, model);
        return item;
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }
}
