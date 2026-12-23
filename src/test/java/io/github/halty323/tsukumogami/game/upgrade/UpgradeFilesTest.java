package io.github.halty323.tsukumogami.game.upgrade;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.halty323.tsukumogami.core.Upgrade;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Checks the files of every upgrade, so a new one can't be finished halfway. Its recipe is checked in the game tests. */
class UpgradeFilesTest {
    private static final String ASSETS = "/assets/tsukumogami/";

    @Test void everyUpgradeHasAPictureAndTexts() throws IOException {
        var missing = new ArrayList<String>();
        try (var file = UpgradeFilesTest.class.getResourceAsStream(ASSETS + "lang/en_us.json")) {
            var texts = JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var upgrade : Upgrade.values()) {
                var name = upgrade.name().toLowerCase(Locale.ROOT);
                for (var path : List.of("items/%s.json", "models/item/%s.json", "textures/item/%s.png")) {
                    if (UpgradeFilesTest.class.getResource(ASSETS + path.formatted(name)) == null) missing.add(path.formatted(name));
                }
                for (var key : List.of("item.tsukumogami.%s", "tsukumogami.upgrade.%s.1", "tsukumogami.upgrade.%s.2")) {
                    if (!texts.has(key.formatted(name))) missing.add(key.formatted(name));
                }
            }
        }
        assertEquals(List.of(), missing);
    }
}
