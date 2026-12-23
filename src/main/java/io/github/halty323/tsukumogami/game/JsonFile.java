package io.github.halty323.tsukumogami.game;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.server.dedicated.Settings;

/** Settings that the server and the client both need, so both read them straight from the mod. */
public final class JsonFile {
    /** Written like #ffcc00. */
    public static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(text -> text.matches("#[0-9a-fA-F]{6}")
            ? DataResult.success(Integer.parseInt(text.substring(1), 16))
            : DataResult.error(() -> "Not a color like #ffcc00: " + text), color -> "#%06x".formatted(color));

    private JsonFile() {}

    /** @param path inside the jar, starting with / */
    public static <T> T read(String path, Codec<T> codec) {
        try (var in = JsonFile.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing " + path);
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return codec.parse(JsonOps.INSTANCE, json).getOrThrow(error -> new IllegalStateException(path + ": " + error));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
