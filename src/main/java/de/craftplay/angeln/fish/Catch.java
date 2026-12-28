package de.craftplay.angeln.fish;

import java.util.UUID;

/** Ein konkreter gefangener Fisch. */
public record Catch(Species species, double cm, double kg, int stars, UUID angler) {
}
