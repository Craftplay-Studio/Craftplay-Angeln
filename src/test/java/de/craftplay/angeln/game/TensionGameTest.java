package de.craftplay.angeln.game;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TensionGameTest {
    private static final int GAMES = 1500;

    private record Result(double wins, double seconds) {
    }

    /** Spieler mit 200 ms Reaktionszeit, der grob vorausschaut. */
    private static Result play(double difficulty, TensionGame.Bonus bonus) {
        int wins = 0;
        long ticks = 0;
        for (int seed = 0; seed < GAMES; seed++) {
            TensionGame game = new TensionGame(difficulty, bonus, 600, new Random(seed));
            ArrayDeque<Boolean> delay = new ArrayDeque<>();
            for (int i = 0; i < 4; i++) delay.add(false);
            do {
                delay.add(game.marker() + game.speed() * 9 < game.zoneCenter());
                ticks++;
            } while (game.tick(delay.remove()) == TensionGame.State.RUNNING);
            if (game.progress() >= 1) wins++;
        }
        return new Result((double) wins / GAMES, ticks / 20.0 / GAMES);
    }

    @Test
    void rareFishFightHarderAndUpgradesHelp() {
        double[] difficulties = {0.10, 0.28, 0.48, 0.68, 0.88};
        double before = 1.01;
        for (double difficulty : difficulties) {
            Result plain = play(difficulty, TensionGame.Bonus.NONE);
            Result upgraded = play(difficulty, new TensionGame.Bonus(0.4, 0.4, 0.075));
            System.out.printf("Schwierigkeit %.2f: %.1f%% in %.1f s, voll verbessert %.1f%% in %.1f s%n", difficulty,
                    plain.wins() * 100, plain.seconds(), upgraded.wins() * 100, upgraded.seconds());
            assertTrue(plain.wins() <= before + 0.02);
            assertTrue(upgraded.wins() >= plain.wins());
            assertTrue(plain.seconds() > 2 && plain.seconds() < 20);
            before = plain.wins();
        }
        assertTrue(play(0.10, TensionGame.Bonus.NONE).wins() > 0.9);
        double legendary = play(0.88, TensionGame.Bonus.NONE).wins();
        assertTrue(legendary > 0.15 && legendary < 0.8, "legendär: " + legendary);
    }

    @Test
    void doingNothingOrOnlySneakingLoses() {
        for (boolean sneak : new boolean[]{false, true}) {
            int wins = 0;
            for (int seed = 0; seed < 500; seed++) {
                TensionGame game = new TensionGame(0.10, TensionGame.Bonus.NONE, 600, new Random(seed));
                while (game.tick(sneak) == TensionGame.State.RUNNING) ;
                if (game.progress() >= 1) wins++;
            }
            assertTrue(wins < 25, "Siege ohne Steuerung: " + wins);
        }
    }

    @Test
    void timeLimitEndsTheGame() {
        TensionGame game = new TensionGame(0.5, TensionGame.Bonus.NONE, 10, new Random(1));
        int ticks = 1;
        while (game.tick(false) == TensionGame.State.RUNNING) ticks++;
        assertEquals(10, ticks);
    }
}
