package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Everything a player has learned about their gear, the newest first. It belongs to the player, not to the notebook. */
public record Notes(List<Page> pages) {
    public static final Notes EMPTY = new Notes(List.of());

    public Notes {
        pages = List.copyOf(pages);
    }

    public Optional<Page> page(UUID spirit) {
        return pages.stream().filter(page -> page.spirit().equals(spirit)).findFirst();
    }

    public Notes learnRitual(Spirit spirit, BodyType body, Ritual ritual) {
        boolean machineKnown = page(spirit.id()).map(Page::machineKnown).orElse(false);
        return onTop(new Page(spirit.id(), spirit.name(), body, Optional.of(ritual), machineKnown));
    }

    public Notes learnMachine(Spirit spirit, BodyType body) {
        return onTop(new Page(spirit.id(), spirit.name(), body, page(spirit.id()).flatMap(Page::ritual), true));
    }

    /** After the ritual, or when the spirit moved out. */
    public Notes forgetRitual(UUID spirit) {
        return new Notes(pages.stream().map(page -> page.spirit().equals(spirit)
                ? new Page(page.spirit(), page.spiritName(), page.body(), Optional.empty(), page.machineKnown()) : page).toList());
    }

    /** After the spirit got another name. */
    public Notes rename(UUID spirit, String name) {
        return new Notes(pages.stream().map(page -> page.spirit().equals(spirit)
                ? new Page(page.spirit(), name, page.body(), page.ritual(), page.machineKnown()) : page).toList());
    }

    private Notes onTop(Page newest) {
        var all = new ArrayList<Page>();
        all.add(newest);
        pages.stream().filter(page -> !page.spirit().equals(newest.spirit())).forEach(all::add);
        return new Notes(all);
    }
}
