package de.craftplay.angeln.fish;

import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** Würfelt Größe und Qualität und berechnet den Preis. Ohne Serverzugriff. */
public final class CatchRoller {
    public static final int MAX_STARS = 5;

    private CatchRoller() {
    }

    /**
     * @param accuracy     Anteil der Zeit im grünen Bereich, 0 bis 1
     * @param qualityBonus Bonus durch das Haken-Upgrade
     */
    public static Catch roll(Species species, double accuracy, double qualityBonus, UUID angler, RandomGenerator random) {
        double size = (random.nextDouble() + random.nextDouble()) / 2;
        double cm = roundCm(species.minCm() + size * (species.maxCm() - species.minCm()));
        double kg = weight(species, cm) * (0.92 + random.nextDouble() * 0.16);
        double quality = random.nextDouble() * 0.55 + Math.clamp(accuracy, 0, 1) * 0.35 + qualityBonus;
        return new Catch(species, cm, kg, stars(quality), angler);
    }

    /** Gewicht wächst mit der dritten Potenz der Länge. */
    public static double weight(Species species, double cm) {
        return species.maxKg() * Math.pow(cm / species.maxCm(), 3);
    }

    static int stars(double quality) {
        if (quality < 0.40) return 1;
        if (quality < 0.58) return 2;
        if (quality < 0.74) return 3;
        if (quality < 0.88) return 4;
        return MAX_STARS;
    }

    static double roundCm(double cm) {
        return cm >= 20 ? Math.round(cm) : Math.round(cm * 10) / 10.0;
    }

    public static double price(Catch fish, double factor, List<Double> starFactors) {
        Species species = fish.species();
        double size = Math.clamp((fish.cm() - species.minCm()) / (species.maxCm() - species.minCm()), 0, 1);
        double value = species.price() * (0.6 + 0.8 * size) * starFactors.get(fish.stars() - 1) * factor;
        return Math.round(value * 100) / 100.0;
    }
}
