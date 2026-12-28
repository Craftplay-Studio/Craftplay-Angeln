package de.craftplay.angeln.event;

import de.craftplay.angeln.fish.Catch;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Wertung eines Angel-Events, ohne Serverzugriff. Bei Gleichstand liegt vorne, wer den Stand zuerst erreicht hat. */
public final class Contest {
    private static final Comparator<Catch> RARITY =
            Comparator.<Catch>comparingInt(c -> c.species().rarity().rank()).thenComparingInt(Catch::stars);

    /**
     * @param millimeters Summe aller Längen; ganzzahlig, damit gleiche Summen wirklich gleich sind
     * @param best        seltenster Fisch, bei gleicher Seltenheit der mit mehr Sternen
     * @param since       laufende Nummer des Fangs, mit dem der gewertete Stand erreicht wurde
     */
    public record Score(UUID player, String name, int count, long millimeters, Catch best, int since) {
        public double cm() {
            return millimeters / 10.0;
        }
    }

    private final ContestMode mode;
    private final int minCatches;
    private final Map<UUID, Score> scores = new HashMap<>();
    private int catches;

    /** @param minCatchesShortest so viele Fische braucht man bei {@link ContestMode#KUERZESTE} für die Wertung */
    public Contest(ContestMode mode, int minCatchesShortest) {
        this.mode = mode;
        this.minCatches = mode == ContestMode.KUERZESTE ? minCatchesShortest : 1;
    }

    public ContestMode mode() {
        return mode;
    }

    public void add(UUID player, String name, Catch fish) {
        catches++;
        long millimeters = Math.round(fish.cm() * 10);
        Score old = scores.get(player);
        if (old == null) {
            scores.put(player, new Score(player, name, 1, millimeters, fish, catches));
            return;
        }
        boolean better = RARITY.compare(fish, old.best()) > 0;
        int since = mode == ContestMode.SELTENSTER && !better ? old.since() : catches;
        scores.put(player, new Score(player, name, old.count() + 1, old.millimeters() + millimeters,
                better ? fish : old.best(), since));
    }

    /** Alle gewerteten Spieler, der Beste zuerst. */
    public List<Score> ranking() {
        Comparator<Score> order = switch (mode) {
            case GESAMTLAENGE -> Comparator.comparingLong(Score::millimeters).reversed();
            case KUERZESTE -> Comparator.comparingLong(Score::millimeters);
            case SELTENSTER -> Comparator.comparing(Score::best, RARITY).reversed();
            case MEISTE -> Comparator.comparingInt(Score::count).reversed();
        };
        return scores.values().stream().filter(s -> s.count() >= minCatches)
                .sorted(order.thenComparingInt(Score::since)).toList();
    }

    /** So viele Fische fehlen dem Spieler noch, um gewertet zu werden. */
    public int missing(UUID player) {
        Score score = scores.get(player);
        return Math.max(0, minCatches - (score == null ? 0 : score.count()));
    }

    /** Alle, die mindestens einen Fisch gefangen haben. */
    public Set<UUID> participants() {
        return Set.copyOf(scores.keySet());
    }
}
