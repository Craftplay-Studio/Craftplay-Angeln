package de.craftplay.angeln;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Texte aus der nachrichten.yml (MiniMessage). Platzhalter werden als Paare aus Name und Wert übergeben. */
public final class Texts {
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    /** Ältere Textdateien nennen den früheren festen Namen /angeln. */
    private static final Pattern OLD_COMMAND = Pattern.compile("/angeln\\b");
    private final ConfigurationSection source;
    private final String command;

    /** @param command Name des Hauptbefehls für den Platzhalter {@code <befehl>} */
    public Texts(ConfigurationSection source, String command) {
        this.source = source;
        this.command = command;
    }

    public Texts withCommand(String name) {
        return new Texts(source, name);
    }

    public Component get(String key, Object... placeholders) {
        // getString(key, key) würde Texte übergehen, die nur in der mitgelieferten Datei stehen.
        String text = source.getString(key);
        return parse(text == null ? key : text, placeholders);
    }

    /** Mehrzeiliger Text, z. B. für Item-Beschreibungen. */
    public List<Component> lines(String key, Object... placeholders) {
        List<Component> result = new ArrayList<>();
        for (String line : source.getStringList(key)) result.add(parse(line, placeholders));
        return result;
    }

    public void send(Audience target, String key, Object... placeholders) {
        target.sendMessage(get("prefix").append(get(key, placeholders)));
    }

    private Component parse(String text, Object... placeholders) {
        TagResolver.Builder tags = TagResolver.builder();
        tags.resolver(Placeholder.unparsed("befehl", command));
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String name = (String) placeholders[i];
            tags.resolver(placeholders[i + 1] instanceof Component c
                    ? Placeholder.component(name, c)
                    : Placeholder.unparsed(name, String.valueOf(placeholders[i + 1])));
        }
        return MINI.deserialize(OLD_COMMAND.matcher(text).replaceAll("/<befehl>"), tags.build()).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static String cm(double cm) {
        return cm == Math.rint(cm) ? String.valueOf((long) cm) : String.format(Locale.GERMANY, "%.1f", cm);
    }

    public static String kg(double kg) {
        return kg >= 1 ? String.format(Locale.GERMANY, "%.1f kg", kg) : String.format(Locale.GERMANY, "%.0f g", Math.max(1, kg * 1000));
    }

    public static String stars(int stars) {
        return "★".repeat(stars);
    }
}
