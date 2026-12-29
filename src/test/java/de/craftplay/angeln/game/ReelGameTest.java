package de.craftplay.angeln.game;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ReelGameTest {
    private static final int GAMES = 4000;
    /** Wie bereich-breite in der mitgelieferten config.yml. */
    private static final double ZONE = 0.85;

    private record Result(double wins, double seconds, double accuracy) {
    }

    /** Spieler, der auf die Mitte zielt und dabei um etwa 80 ms streut. */
    private static Result play(double difficulty, ReelGame.Bonus bonus) {
        int wins = 0;
        long ticks = 0;
        double accuracy = 0;
        for (int seed = 0; seed < GAMES; seed++) {
            Random random = new Random(seed);
            ReelGame game = new ReelGame(difficulty, bonus, ZONE, 600, new Random(seed + 100_000));
            int wait = -1;
            while (game.tick() == ReelGame.State.RUNNING) {
                ticks++;
                double toCenter = (game.zoneCenter() - game.marker()) / game.velocity();
                if (wait < 0 && toCenter >= 6 && toCenter < 7) wait = (int) Math.max(0, Math.round(toCenter + random.nextGaussian() * 1.6));
                if (wait >= 0 && wait-- == 0) game.click(0);
            }
            if (game.state() == ReelGame.State.WON) {
                wins++;
                accuracy += game.accuracy();
            }
        }
        return new Result((double) wins / GAMES, ticks / 20.0 / GAMES, accuracy / Math.max(1, wins));
    }

    @Test
    void rareFishFightHarderAndUpgradesHelp() {
        double before = 1.01;
        for (double difficulty : new double[]{0.10, 0.28, 0.48, 0.68, 0.88}) {
            Result plain = play(difficulty, ReelGame.Bonus.NONE);
            Result upgraded = play(difficulty, new ReelGame.Bonus(0.4, 0.4, 0.075));
            System.out.printf("Schwierigkeit %.2f: %.1f%% in %.1f s (genau %.2f), voll verbessert %.1f%% in %.1f s%n", difficulty,
                    plain.wins() * 100, plain.seconds(), plain.accuracy(), upgraded.wins() * 100, upgraded.seconds());
            assertTrue(plain.wins() <= before + 0.02);
            assertTrue(upgraded.wins() >= plain.wins());
            assertTrue(plain.seconds() > 1 && plain.seconds() < 20);
            before = plain.wins();
        }
        assertTrue(play(0.10, ReelGame.Bonus.NONE).wins() > 0.9);
        double legendary = play(0.88, ReelGame.Bonus.NONE).wins();
        assertTrue(legendary > 0.35 && legendary < 0.8, "legendär: " + legendary);
    }

    /** Jede einzelne Upgrade-Art muss für sich bei schweren Fischen etwas bringen. */
    @Test
    void everyUpgradeHelpsOnItsOwn() {
        double plain = play(0.88, ReelGame.Bonus.NONE).wins();
        for (ReelGame.Bonus bonus : new ReelGame.Bonus[]{new ReelGame.Bonus(0.4, 0, 0), new ReelGame.Bonus(0, 0.4, 0), new ReelGame.Bonus(0, 0, 0.075)}) {
            double wins = play(0.88, bonus).wins();
            System.out.printf("%s: %.1f%% statt %.1f%%%n", bonus, wins * 100, plain * 100);
            assertTrue(wins > plain + 0.05, bonus + ": " + wins);
        }
    }

    @Test
    void blindClickingRarelyCatchesRareFish() {
        int wins = 0;
        for (int seed = 0; seed < 1000; seed++) {
            ReelGame game = new ReelGame(0.88, ReelGame.Bonus.NONE, ZONE, 600, new Random(seed));
            while (game.tick() == ReelGame.State.RUNNING) game.click(0);
            if (game.state() == ReelGame.State.WON) wins++;
        }
        assertTrue(wins < 100, "Siege durch Dauerklicken: " + wins);
    }

    @Test
    void clicksAreJudgedByWhatThePlayerSaw() {
        for (int lag : new int[]{0, 3, 6, 40}) {
            ReelGame game = new ReelGame(0, ReelGame.Bonus.NONE, ZONE, 600, new Random(5));
            do game.tick();
            while (Math.abs(game.marker() - game.zoneCenter()) > 0.02 || game.progress() < 0.4);
            for (int i = 0; i < Math.min(lag, ReelGame.MAX_LAG); i++) game.tick();
            assertEquals(ReelGame.Click.HIT, game.click(lag), "Verzögerung " + lag);
        }
    }

    @Test
    void doubleClicksAndEarlyClicksAreIgnored() {
        ReelGame game = new ReelGame(0.5, ReelGame.Bonus.NONE, ZONE, 600, new Random(1));
        game.tick();
        assertEquals(ReelGame.Click.IGNORED, game.click(0));
        for (int i = 0; i < ReelGame.GRACE_TICKS; i++) game.tick();
        assertNotEquals(ReelGame.Click.IGNORED, game.click(0));
        assertEquals(ReelGame.Click.IGNORED, game.click(0));
    }

    @Test
    void doingNothingLosesAtTheTimeLimit() {
        ReelGame game = new ReelGame(0.1, ReelGame.Bonus.NONE, ZONE, 100, new Random(1));
        int ticks = 1;
        while (game.tick() == ReelGame.State.RUNNING) ticks++;
        assertEquals(100, ticks);
        assertEquals(ReelGame.State.LOST, game.state());
    }

    /** Früher suchte das Spiel bei sehr breitem Bereich endlos nach einem neuen Platz. */
    @Test
    void hugeZoneSettingsStillLeaveRoomToAim() {
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () -> {
            for (int seed = 0; seed < 500; seed++) {
                ReelGame game = new ReelGame(0, new ReelGame.Bonus(0, 0, 5), 10, 600, new Random(seed));
                while (game.tick() == ReelGame.State.RUNNING) game.click(0);
            }
        });
    }
}
