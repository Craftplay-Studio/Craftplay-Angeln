package de.craftplay.angeln.fish;

import java.util.Set;

/** Eine Fischart aus der fische.yml. */
public record Species(String id, String name, Area area, Rarity rarity, double minCm, double maxCm, double maxKg,
                      double price, String model, Set<String> biomes, Time time) {

    public enum Time {
        IMMER, TAG, NACHT;

        public boolean matches(boolean day) {
            return this == IMMER || (this == TAG) == day;
        }
    }

    public boolean livesIn(String biome) {
        return biomes.isEmpty() || biomes.contains(biome);
    }
}
