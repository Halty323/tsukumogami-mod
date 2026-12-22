package io.github.halty323.tsukumogami.game;

import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.GearMaterial;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.game.gear.GearMaterials;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Checks the real settings file and pictures, so a forgotten or wrongly sized picture is found right away. */
class LookFileTest {
    @Test void everyItemHasABodyAndEverySpiritHasEyes() {
        for (var type : LookFile.book().items().keySet()) {
            assertTrue(LookFile.book().items().get(type).body().containsKey(LookLayer.BODY), type + " has no body");
        }
        assertTrue(LookFile.book().face().containsKey(LookLayer.EYES));
    }

    @Test void everyStyleHasAPictureOfTheRightSize() throws Exception {
        var problems = new ArrayList<String>();
        for (var type : LookFile.book().items().keySet()) {
            var body = LookFile.book().items().get(type).body();
            check(type, body, body.get(LookLayer.BODY).styles(), problems);
            check(type, LookFile.book().face(), List.of(), problems);
        }
        assertEquals(List.of(), problems);
    }

    private static void check(BodyType type, Map<LookLayer, LookBook.Options> layers, List<String> bodies,
                              List<String> problems) throws Exception {
        for (var entry : layers.entrySet()) {
            var layer = entry.getKey();
            for (var picture : entry.getValue().pictures(bodies)) {
                var path = "/assets/tsukumogami/textures/" + LookFile.picturePath(type, layer, picture) + ".png";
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

    @Test void everythingButThePotatoHasALook() {
        var expected = EnumSet.complementOf(EnumSet.of(BodyType.POTATO));
        assertEquals(expected, LookFile.book().items().keySet());
    }

    @Test void everyMaterialHasItsOwnColour() {
        var colors = GearMaterials.all().values().stream().map(GearMaterial::color).toList();
        assertEquals(colors.size(), Set.copyOf(colors).size(), "two materials look the same");
    }

    @Test void everyArmorStyleHasAPictureForWhenItIsWorn() throws Exception {
        var problems = new ArrayList<String>();
        for (var type : LookFile.book().items().keySet()) {
            if (!type.isArmor()) continue;
            var body = LookFile.book().items().get(type).body();
            for (var entry : body.entrySet()) {
                for (var picture : entry.getValue().pictures(body.get(LookLayer.BODY).styles())) {
                    checkWorn(LookFile.wornPicturePath(type, entry.getKey(), picture), 32, problems);
                }
            }
            for (var picture : LookFile.book().face().get(LookLayer.EYES).pictures(List.of())) {
                for (int frame = 0; frame < LookLayer.EYES.frames(); frame++) {
                    checkWorn(LookFile.wornEyesPath(type, picture, frame, true), 32, problems);
                    checkWorn(LookFile.wornEyesPath(type, picture, frame, false), 32, problems);
                }
            }
        }
        checkWorn(LookFile.WORN_BY_BABIES, 64, problems);
        assertEquals(List.of(), problems);
    }

    private static void checkWorn(String path, int height, List<String> problems) throws Exception {
        try (var in = LookFile.class.getResourceAsStream("/assets/tsukumogami/textures/" + path + ".png")) {
            if (in == null) {
                problems.add("missing " + path);
                return;
            }
            var image = ImageIO.read(in);
            if (image.getWidth() != 64 || image.getHeight() != height) problems.add(path + " must be 64x" + height);
        }
    }

    /** Pixels outside the item would be cut off in the inventory. */
    @Test void movedFacesStayInsideTheItem() throws Exception {
        var problems = new ArrayList<String>();
        for (var type : LookFile.book().items().keySet()) {
            for (var move : LookFile.book().items().get(type).offsets().entrySet()) {
                var layer = move.getKey();
                var offset = move.getValue();
                for (var picture : LookFile.book().face().get(layer).pictures(List.of())) {
                    var path = "/assets/tsukumogami/textures/" + LookFile.picturePath(type, layer, picture) + ".png";
                    var image = ImageIO.read(LookFile.class.getResource(path));
                    for (int y = 0; y < image.getHeight(); y++) {
                        for (int x = 0; x < image.getWidth(); x++) {
                            if (image.getRGB(x, y) >>> 24 == 0) continue;
                            int movedX = x % 16 + offset.x();
                            int movedY = y % 16 + offset.y();
                            if (movedX < 0 || movedX > 15 || movedY < 0 || movedY > 15) {
                                problems.add(type + " " + path + " at " + x + "," + y);
                            }
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), problems);
    }
}
