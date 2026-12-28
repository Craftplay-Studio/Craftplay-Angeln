package de.craftplay.angeln.fish;

import java.util.List;
import java.util.Set;

/** Ein Gebiet des Fischlexikons samt Belohnung. */
public record Area(String id, String name, String icon, boolean underground, Set<String> biomes,
                   List<String> keywords, Reward reward) {

    public record Reward(double money, int experience, List<String> commands) {
    }
}
