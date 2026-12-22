package io.github.halty323.tsukumogami.client;

import dev.tr7zw.entityculling.EntityCullingModBase;

/**
 * The mod Entity Culling doesn't draw monsters behind walls, but those are the ones that a lantern outlines. This class
 * may only be used when that mod is installed.
 */
final class EntityCullingSupport {
    static final String ID = "entityculling";

    private EntityCullingSupport() {}

    static void register() {
        EntityCullingModBase.instance.addDynamicEntityWhitelist(MonsterGlow::isOutlined);
    }
}
