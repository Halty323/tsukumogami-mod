package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.core.Upgrade;
import net.minecraft.world.item.Item;

/** An upgrade that isn't installed yet. */
public final class UpgradeItem extends Item {
    private final Upgrade upgrade;

    UpgradeItem(Upgrade upgrade, Properties properties) {
        super(properties);
        this.upgrade = upgrade;
    }

    public Upgrade upgrade() {
        return upgrade;
    }
}
