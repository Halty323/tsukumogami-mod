package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JumpTest {
    /** Where a player's highest point is, tick by tick as in the game: move, then fall faster, then slow down in the air. */
    private static double highestPoint(double speed) {
        double height = 0;
        while (speed > 0) {
            height += speed;
            speed = (speed - 0.08) * 0.98;
        }
        return height;
    }

    @Test
    void pistonsJumpOntoAsManyBlocksAsTheySay() {
        for (int level = 1; level <= Upgrade.PISTONS.maxLevel(); level++) {
            int blocks = Upgrade.PISTONS.amount(level);
            double height = highestPoint(Jump.speedFor(blocks));
            assertTrue(height > blocks + 0.1 && height < blocks + 0.4, blocks + " blocks: " + height);
        }
    }
}
