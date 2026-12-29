package de.craftplay.angeln;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.function.IntFunction;

/** Anzeige im Stil des Craftplay-Rezeptbuchs. Die Bilder liegen im Resourcepack unter assets/craftplay_angeln. */
public final class Graphics {
    /** AUTO: für Spieler, die das Server-Resourcepack geladen haben. */
    public enum Mode {AUTO, AN, AUS}

    /** Menübilder in der Reihenfolge der Zeichen ab U+E000 in der Schriftart craftplay_angeln:gui. */
    public enum Background {
        MAIN, LIST, SELL, UPGRADE;

        private char glyph() {
            return (char) (0xE000 + ordinal());
        }
    }

    private static final String NAMESPACE = "craftplay_angeln";
    private static final Key MENU_FONT = Key.key(NAMESPACE, "gui");
    private static final Key GAME_FONT = Key.key(NAMESPACE, "spiel");
    private static final TextColor BANNER_TEXT = TextColor.color(0xFFE2A0);
    private static final int MENU_WIDTH = 176;
    private static final int MENU_BANNER = 130;

    private Graphics() {
    }

    public static boolean shownTo(Player player, Mode mode) {
        if (mode == Mode.AUS || bedrock(player)) return false;
        return mode == Mode.AN || player.getResourcePackStatus() == Status.SUCCESSFULLY_LOADED;
    }

    private static boolean bedrock(Player player) {
        String client = player.getClientBrandName();
        // Floodgate vergibt an Bedrock-Spieler UUIDs, deren erste Hälfte 0 ist.
        return player.getUniqueId().getMostSignificantBits() == 0
                || client != null && client.toLowerCase(Locale.ROOT).contains("geyser");
    }

    /** Menütitel; mit Grafik zeichnet er zugleich den Hintergrund. */
    public static Component title(boolean graphic, Background background, Component title) {
        if (!graphic) return title;
        String text = fit(title, MENU_BANNER);
        int left = (MENU_WIDTH - width(text)) / 2;
        // Der Titel beginnt 8 Pixel vom Rand: zurück an den Rand, Bild zeichnen (177 breit), dann zur Textmitte.
        return Component.empty()
                .append(Component.text(space(-8) + background.glyph() + space(left - MENU_WIDTH - 1), NamedTextColor.WHITE).font(MENU_FONT))
                .append(Component.text(text, BANNER_TEXT));
    }

    public static void applyModel(ItemStack item, String model) {
        item.editMeta(meta -> meta.setItemModel(new NamespacedKey(NAMESPACE, model)));
    }

    /**
     * Bild aus der Minispiel-Schriftart mit mittigem Bannertext.
     *
     * @param picture liefert das Bild; die Schreibstelle steht danach an der übergebenen Stelle
     */
    public static Component gamePicture(int width, int bannerWidth, Component banner, IntFunction<String> picture) {
        String text = fit(banner, bannerWidth);
        int textWidth = width(text);
        int left = (width - textWidth) / 2;
        return Component.text().shadowColor(ShadowColor.none())
                .append(Component.text(picture.apply(left), NamedTextColor.WHITE).font(GAME_FONT))
                .append(Component.text(text, BANNER_TEXT))
                .append(Component.text(space(width - left - textWidth)).font(GAME_FONT))
                .build();
    }

    private static String fit(Component component, int width) {
        String text = PlainTextComponentSerializer.plainText().serialize(component);
        while (text.length() > 1 && width(text) > width) {
            text = text.substring(0, text.length() - (text.endsWith("…") ? 2 : 1)).stripTrailing() + "…";
        }
        return text;
    }

    /** Leerraum aus Zweierpotenzen, auch rückwärts. Beide Schriftarten enthalten diese Zeichen. */
    public static String space(int pixels) {
        StringBuilder result = new StringBuilder();
        char base = pixels < 0 ? '\uF800' : '\uF810';
        for (int bit = 0; bit < 8; bit++) {
            if ((Math.abs(pixels) >> bit & 1) == 1) result.append((char) (base + bit));
        }
        return result.toString();
    }

    /** Breite in der normalen Minecraft-Schrift. */
    static int width(String text) {
        int sum = 0;
        for (char c : text.toCharArray()) {
            sum += switch (c) {
                case 'i', '!', '|', '.', ',', ':', ';', '\'', 'í', 'ì' -> 2;
                case 'l', '`', '’' -> 3;
                case ' ', 't', 'I', '[', ']', '(', ')', '{', '}', '*', '"' -> 4;
                case 'f', 'k', '<', '>' -> 5;
                case '@', '~', '–' -> 7;
                case '…' -> 8;
                default -> 6;
            };
        }
        return sum;
    }
}
