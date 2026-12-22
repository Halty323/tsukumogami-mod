package io.github.halty323.tsukumogami.game;

import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Checks the real settings file and pictures, so a forgotten or wrongly sized picture is found right away. */
class LookFileTest {
    @Test void everyItemHasABodyAndEverySpiritHasEyes() {
        for (var kind : SpiritKind.values()) {
            assertTrue(LookFile.book().items().get(kind).body().containsKey(LookLayer.BODY), kind + " has no body");
        }
        assertTrue(LookFile.book().face().containsKey(LookLayer.EYES));
    }

    @Test void everyStyleHasAPictureOfTheRightSize() throws Exception {
        var problems = new ArrayList<String>();
        for (var kind : SpiritKind.values()) {
            var body = LookFile.book().items().get(kind).body();
            check(kind, body, body.get(LookLayer.BODY).styles(), problems);
            check(kind, LookFile.book().face(), List.of(), problems);
        }
        assertEquals(List.of(), problems);
    }

    private static void check(SpiritKind kind, Map<LookLayer, LookBook.Options> layers, List<String> bodies,
                              List<String> problems) throws Exception {
        for (var entry : layers.entrySet()) {
            var layer = entry.getKey();
            for (var picture : entry.getValue().pictures(bodies)) {
                var path = "/assets/tsukumogami/textures/" + LookFile.picturePath(kind, layer, picture) + ".png";
                try (var in = LookFile.class.getResourceAsStream(path)) {
                    if (in == null) {
                        problems.add("missing " + path);
                        continue;
                    }
                    var image = ImageIO.read(in);
                    int width = 16 * layer.frames();
                    if (image.getWidth() != width || image.getHeight() != 32) {
                        problems.add(path + " must be " + width + "x32");
                    }
                }
            }
        }
    }

    /** Pixels outside the item would be cut off in the inventory. */
    @Test void movedFacesStayInsideTheItem() throws Exception {
        var problems = new ArrayList<String>();
        for (var kind : SpiritKind.values()) {
            for (var move : LookFile.book().items().get(kind).offsets().entrySet()) {
                var layer = move.getKey();
                var offset = move.getValue();
                for (var picture : LookFile.book().face().get(layer).pictures(List.of())) {
                    var path = "/assets/tsukumogami/textures/" + LookFile.picturePath(kind, layer, picture) + ".png";
                    var image = ImageIO.read(LookFile.class.getResource(path));
                    for (int y = 0; y < image.getHeight(); y++) {
                        for (int x = 0; x < image.getWidth(); x++) {
                            if (image.getRGB(x, y) >>> 24 == 0) continue;
                            int movedX = x % 16 + offset.x();
                            int movedY = y % 16 + offset.y();
                            if (movedX < 0 || movedX > 15 || movedY < 0 || movedY > 15) {
                                problems.add(kind + " " + path + " at " + x + "," + y);
                            }
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), problems);
    }
}
