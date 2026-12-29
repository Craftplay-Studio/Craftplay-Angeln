package de.craftplay.angeln.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Prüft die Anzeige gegen die Zeichen, die wirklich im Resourcepack liegen. */
class ReelGraphicTest {
    private static Map<Integer, Integer> advances() throws Exception {
        Path assets = Path.of("resourcepack/assets/craftplay_angeln");
        Map<Integer, Integer> result = new HashMap<>();
        for (var element : JsonParser.parseString(Files.readString(assets.resolve("font/spiel.json"))).getAsJsonObject().getAsJsonArray("providers")) {
            JsonObject provider = element.getAsJsonObject();
            if (provider.get("type").getAsString().equals("space")) {
                provider.getAsJsonObject("advances").entrySet().forEach(e -> result.put(e.getKey().codePointAt(0), e.getValue().getAsInt()));
            } else {
                String file = provider.get("file").getAsString().split(":")[1];
                int width = ImageIO.read(assets.resolve("textures/" + file).toFile()).getWidth();
                result.put(provider.getAsJsonArray("chars").get(0).getAsString().codePointAt(0), width + 1);
            }
        }
        return result;
    }

    @Test
    void widthNeverChangesSoThePictureStaysInPlace() throws Exception {
        Map<Integer, Integer> advances = advances();
        for (int seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            ReelGame game = new ReelGame(random.nextDouble(), new ReelGame.Bonus(0, 0, 0.075 * random.nextDouble()), 0.3 + random.nextDouble() * 2, 600, random);
            while (game.tick() == ReelGame.State.RUNNING) {
                if (random.nextInt(15) == 0) game.click(0);
                for (ReelGame.Click feedback : ReelGame.Click.values()) {
                    String text = ReelGraphic.render(game, feedback, 40);
                    int width = text.chars().map(c -> {
                        assertTrue(advances.containsKey(c), "Zeichen fehlt im Resourcepack: " + Integer.toHexString(c));
                        return advances.get(c);
                    }).sum();
                    assertEquals(40, width);
                }
            }
        }
    }

    /** Beispiele für tools/vorschau.py. */
    @Test
    void writesSamplesForThePreview() throws Exception {
        StringBuilder out = new StringBuilder();
        double[][] cases = {{0.10, 1, 8}, {0.48, 5, 25}, {0.88, 9, 40}};
        ReelGame.Click[] feedback = {ReelGame.Click.IGNORED, ReelGame.Click.HIT, ReelGame.Click.MISS};
        for (int i = 0; i < cases.length; i++) {
            ReelGame game = new ReelGame(cases[i][0], ReelGame.Bonus.NONE, 0.85, 600, new Random((long) cases[i][1]));
            for (int t = 0; t < cases[i][2]; t++) game.tick();
            if (i == 2) for (int n = 0; n < 60 && game.progress() > 0.25; n++) {
                game.tick();
                if (Math.abs(game.marker() - game.zoneCenter()) > game.zoneWidth()) game.click(0);
            }
            out.append(ReelGraphic.render(game, feedback[i], 0)).append('\n');
        }
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/minispiel-beispiele.txt"), out);
    }
}
