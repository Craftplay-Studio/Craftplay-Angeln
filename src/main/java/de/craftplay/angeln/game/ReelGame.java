package de.craftplay.angeln.game;

import java.util.random.RandomGenerator;

/**
 * Spiellogik des Minispiels ohne Serverzugriff. Ein Strich fährt hin und her, ein Klick im grünen Bereich
 * holt den Fisch näher heran, ein Klick daneben lässt ihn entkommen. Ein Aufruf von {@link #tick} entspricht einem Servertick.
 */
public final class ReelGame {
    public enum State {RUNNING, WON, LOST}

    /** IGNORED heißt: zu früh oder zu schnell nach dem letzten Klick, ohne Wirkung. */
    public enum Click {HIT, MISS, IGNORED}

    /** Boni durch Angel-Upgrades; alles 0 ohne Upgrades. */
    public record Bonus(double line, double reel, double grip) {
        public static final Bonus NONE = new Bonus(0, 0, 0);
    }

    static final int GRACE_TICKS = 12;
    static final int CLICK_PAUSE = 4;
    /** So viele Ticks Verzögerung der Verbindung werden höchstens ausgeglichen. */
    static final int MAX_LAG = 6;
    private static final double MIN_ZONE = 0.03;
    /** Breiter geht es nicht, sonst fände {@link #moveZone} keinen Platz neben dem Strich mehr. */
    private static final double MAX_ZONE = 0.36;

    private final double difficulty;
    private final Bonus bonus;
    private final int maxTicks;
    private final RandomGenerator random;
    private final double zoneWidth;
    private final double speed;
    private final double[] history = new double[MAX_LAG + 2];

    private double marker;
    private int direction = 1;
    private double zoneCenter;
    private double progress = 0.4;
    private int ticks;
    private int lastClick = -CLICK_PAUSE;
    private int clicks;
    private double precision;
    private State state = State.RUNNING;

    /** @param zoneFactor Breite des grünen Bereichs im Verhältnis zur Grundbreite */
    public ReelGame(double difficulty, Bonus bonus, double zoneFactor, int maxTicks, RandomGenerator random) {
        this.difficulty = Math.clamp(difficulty, 0, 1);
        this.bonus = bonus;
        this.maxTicks = maxTicks;
        this.random = random;
        this.zoneWidth = Math.clamp((0.28 - 0.17 * this.difficulty + bonus.grip()) * zoneFactor, MIN_ZONE, MAX_ZONE);
        this.speed = 0.026 + 0.026 * this.difficulty;
        moveZone();
    }

    public State tick() {
        if (state != State.RUNNING) return state;
        ticks++;
        marker += direction * speed;
        if (marker >= 1 || marker <= 0) {
            marker = marker >= 1 ? 2 - marker : -marker;
            direction = -direction;
        }
        history[ticks % history.length] = marker;
        if (ticks > GRACE_TICKS) progress -= 0.0016 * difficulty * lineFactor();
        if (progress <= 0 || ticks >= maxTicks) state = State.LOST;
        return state;
    }

    /**
     * @param lag Ticks zwischen Anzeige und Ankunft des Klicks. Gewertet wird, was der Spieler beim Klicken sah;
     *            ein Tick Spielraum gleicht die Rundung aus.
     */
    public Click click(int lag) {
        if (state != State.RUNNING || ticks <= GRACE_TICKS || ticks - lastClick < CLICK_PAUSE) return Click.IGNORED;
        lastClick = ticks;
        clicks++;
        int seen = Math.clamp(lag, 0, MAX_LAG);
        double distance = Math.min(distance(seen), distance(seen + 1));
        if (distance > zoneWidth / 2) {
            progress -= (0.20 + 0.14 * difficulty) * lineFactor();
            if (progress <= 0) state = State.LOST;
            return Click.MISS;
        }
        double centered = 1 - distance / (zoneWidth / 2);
        precision += 0.4 + 0.6 * centered;
        progress += (0.85 - 0.74 * difficulty) * (0.8 + 0.3 * centered) * (1 + bonus.reel());
        if (progress >= 1) state = State.WON;
        else moveZone();
        return Click.HIT;
    }

    private double distance(int ticksAgo) {
        return Math.abs(history[Math.floorMod(ticks - ticksAgo, history.length)] - zoneCenter);
    }

    private double lineFactor() {
        return Math.max(0.2, 1 - bonus.line());
    }

    /** Neuer Platz mit Abstand zum Strich, damit man erst wieder zielen muss. */
    private void moveZone() {
        do {
            zoneCenter = zoneWidth / 2 + random.nextDouble() * (1 - zoneWidth);
        } while (Math.abs(zoneCenter - marker) < zoneWidth / 2 + 0.12);
    }

    public State state() {
        return state;
    }

    public double marker() {
        return marker;
    }

    /** Bewegung je Tick, negativ nach links. */
    public double velocity() {
        return direction * speed;
    }

    public double zoneCenter() {
        return zoneCenter;
    }

    public double zoneWidth() {
        return zoneWidth;
    }

    public double progress() {
        return Math.clamp(progress, 0, 1);
    }

    /** Wie genau geklickt wurde, 0 bis 1. Klicks daneben zählen 0. */
    public double accuracy() {
        return clicks == 0 ? 0 : precision / clicks;
    }
}
