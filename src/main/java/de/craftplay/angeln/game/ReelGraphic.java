package de.craftplay.angeln.game;

import de.craftplay.angeln.Graphics;

/**
 * Baut die Minispiel-Anzeige aus Zeichen der Schriftart craftplay_angeln:spiel. Zeichen und Maße gehören zu
 * tools/pack_bauen.py. Die Gesamtbreite ist immer {@link #WIDTH}, sonst würde die zentrierte Anzeige wackeln.
 */
final class ReelGraphic {
    static final int WIDTH = 156;
    private static final int TRACK_X = 8;
    private static final int TRACK = 140;
    private static final int MARKER_WIDTH = 5;
    private static final int FISH_WIDTH = 11;
    private static final double DANGER = 0.25;

    private final StringBuilder text = new StringBuilder();
    private int cursor;

    private ReelGraphic() {
    }

    /** Alles außer dem Bannertext, danach steht die Schreibstelle an {@code end}. */
    static String render(ReelGame game, ReelGame.Click feedback, int end) {
        ReelGraphic g = new ReelGraphic();
        g.glyph(0, switch (feedback) {
            case HIT -> '\uE001';
            case MISS -> '\uE002';
            case IGNORED -> '\uE000';
        }, WIDTH);

        int left = pixel(game.zoneCenter() - game.zoneWidth() / 2);
        int right = pixel(game.zoneCenter() + game.zoneWidth() / 2);
        g.strip(left, right - left + 1, '\uE010');
        g.glyph(left, '\uE006', 1);
        g.glyph(right, '\uE006', 1);
        g.glyph(pixel(game.zoneCenter()), '\uE005', 1);

        int pulled = (int) Math.round(game.progress() * TRACK);
        g.strip(TRACK_X, pulled, game.progress() < DANGER ? '\uE030' : '\uE020');
        g.glyph(Math.clamp(TRACK_X + pulled - FISH_WIDTH / 2, TRACK_X - 2, TRACK_X + TRACK - FISH_WIDTH + 2), '\uE004', FISH_WIDTH);

        g.glyph(pixel(game.marker()) - MARKER_WIDTH / 2, '\uE003', MARKER_WIDTH);
        g.moveTo(end);
        return g.text.toString();
    }

    private static int pixel(double position) {
        return TRACK_X + (int) Math.round(Math.clamp(position, 0, 1) * (TRACK - 1));
    }

    /** Fläche aus Streifen, deren Breiten Zweierpotenzen sind. */
    private void strip(int x, int width, char base) {
        for (int bit = 7; bit >= 0; bit--) {
            if ((width >> bit & 1) == 0) continue;
            glyph(x, (char) (base + bit), 1 << bit);
            x += 1 << bit;
        }
    }

    private void glyph(int x, char glyph, int width) {
        moveTo(x);
        text.append(glyph);
        cursor += width + 1; // Minecraft lässt nach jedem Zeichen einen Bildpunkt frei
    }

    private void moveTo(int x) {
        text.append(Graphics.space(x - cursor));
        cursor = x;
    }
}
