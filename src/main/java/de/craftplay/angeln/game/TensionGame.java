package de.craftplay.angeln.game;

import java.util.random.RandomGenerator;

/**
 * Spiellogik des Minispiels ohne Serverzugriff. Ein Aufruf von {@link #tick} entspricht einem Servertick.
 * Schleichen zieht die Markierung nach rechts, loslassen lässt sie nach links zurückfallen.
 */
public final class TensionGame {
    public enum State {RUNNING, WON, LOST}

    /** Boni durch Angel-Upgrades; alles 0 ohne Upgrades. */
    public record Bonus(double line, double reel, double grip) {
        public static final Bonus NONE = new Bonus(0, 0, 0);
    }

    static final int GRACE_TICKS = 25;
    private static final double PULL = 0.0032;
    private static final double SLACK = 0.0028;
    private static final double MAX_SPEED = 0.032;

    private final double difficulty;
    private final Bonus bonus;
    private final int maxTicks;
    private final RandomGenerator random;
    private final double zoneWidth;

    private double marker = 0.5;
    private double speed;
    private double zoneCenter = 0.5;
    private double zoneTarget = 0.5;
    private int retarget;
    private double progress = 0.3;
    private int ticks;
    private int ticksInZone;
    private State state = State.RUNNING;

    public TensionGame(double difficulty, Bonus bonus, int maxTicks, RandomGenerator random) {
        this.difficulty = Math.clamp(difficulty, 0, 1);
        this.bonus = bonus;
        this.maxTicks = maxTicks;
        this.random = random;
        this.zoneWidth = Math.min(0.6, 0.34 - 0.14 * this.difficulty + bonus.grip());
    }

    public State tick(boolean pulling) {
        if (state != State.RUNNING) return state;
        ticks++;
        boolean grace = ticks <= GRACE_TICKS;
        if (!grace) moveZone();

        speed = Math.clamp(speed + (pulling ? PULL : -SLACK), -MAX_SPEED, MAX_SPEED);
        if (!grace && random.nextDouble() < 0.04 * difficulty) {
            speed += (random.nextBoolean() ? 1 : -1) * 0.015 * difficulty;
        }
        marker += speed;
        if (marker <= 0 || marker >= 1) {
            marker = Math.clamp(marker, 0, 1);
            speed = 0;
        }

        if (inZone()) {
            ticksInZone++;
            progress += 0.012 * (1 + bonus.reel()) / (1 + 0.8 * difficulty);
        } else if (!grace) {
            progress -= (0.006 + 0.003 * difficulty) * Math.max(0.2, 1 - bonus.line());
        }
        if (progress >= 1) state = State.WON;
        else if (progress <= 0 || ticks >= maxTicks) state = State.LOST;
        return state;
    }

    private void moveZone() {
        if (--retarget <= 0) {
            double half = zoneWidth / 2;
            zoneTarget = half + random.nextDouble() * (1 - zoneWidth);
            retarget = (int) (45 - 22 * difficulty) + random.nextInt(20);
        }
        double step = 0.004 + 0.011 * difficulty;
        zoneCenter += Math.clamp(zoneTarget - zoneCenter, -step, step);
    }

    public boolean inZone() {
        return Math.abs(marker - zoneCenter) <= zoneWidth / 2;
    }

    public double marker() {
        return marker;
    }

    public double speed() {
        return speed;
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

    public double accuracy() {
        return ticks == 0 ? 0 : (double) ticksInZone / ticks;
    }
}
