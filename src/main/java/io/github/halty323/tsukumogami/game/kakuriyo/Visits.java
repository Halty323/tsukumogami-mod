package io.github.halty323.tsukumogami.game.kakuriyo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.game.Codecs;
import java.util.Optional;
import net.minecraft.core.GlobalPos;

/**
 * What one player and Kakuriyo have to do with each other.
 *
 * @param count how many times they have been there
 * @param well where they came down last, beside the shaft. Empty when it wasn't a well
 * @param wasTaken whether they have woken up there in the night. It happens only once
 */
public record Visits(int count, Optional<GlobalPos> well, boolean wasTaken, State state) {
    public enum State {
        ELSEWHERE,
        FALLING,
        THERE,
        /** In the room with the paper walls. */
        TAKEN
    }

    public static final Visits NONE = new Visits(0, Optional.empty(), false, State.ELSEWHERE);

    public static final MapCodec<Visits> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("count").forGetter(Visits::count),
            GlobalPos.CODEC.optionalFieldOf("well").forGetter(Visits::well),
            Codec.BOOL.fieldOf("was_taken").forGetter(Visits::wasTaken),
            Codecs.VISIT_STATE.fieldOf("state").forGetter(Visits::state)
    ).apply(i, Visits::new));

    public boolean hasBeenThere() {
        return count > 0;
    }

    Visits with(State state) {
        return new Visits(count, well, wasTaken, state);
    }

    Visits through(Optional<GlobalPos> well) {
        return new Visits(count, well, wasTaken, state);
    }

    /** Stands on the square now, once more. */
    Visits arrived() {
        return new Visits(count + 1, well, wasTaken, State.THERE);
    }

    /** As if they had never seen it. */
    Visits forgotten() {
        return new Visits(0, well, wasTaken, state);
    }

    Visits taken() {
        return new Visits(count, well, true, State.TAKEN);
    }
}
