package de.craftplay.angeln.fish;

import net.kyori.adventure.text.format.TextColor;

/** Eine Seltenheitsstufe; {@code rank} 0 ist die häufigste. */
public record Rarity(String id, int rank, String name, TextColor color, double weight, double difficulty,
                     int experience, Meal meal) {

    /** Wirkung des gebratenen Fisches; {@code effect} ist leer, wenn es keine gibt. */
    public record Meal(int nutrition, float saturation, String effect, int seconds, int strength) {
    }
}
