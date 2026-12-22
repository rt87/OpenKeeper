/*
 * Copyright (C) 2014-2026 OpenKeeper
 *
 * OpenKeeper is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * OpenKeeper is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with OpenKeeper.  If not, see <http://www.gnu.org/licenses/>.
 */
package toniarts.openkeeper.view;

import com.jme3.input.RawInputListener;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.math.Vector2f;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Moving the mouse while possessing a creature does not touch the shared
 * {@link Vector2f#ZERO} constant, the game logic compares directions with it
 */
class PossessionMouseTest {

    @AfterEach
    void restore() {
        Vector2f.ZERO.set(0, 0);
    }

    @Test
    void mouseMovementLeavesTheZeroVectorAlone() throws Exception {
        PossessionInteractionState state = new PossessionInteractionState(false) {
            @Override
            protected void onEnter() {
            }

            @Override
            protected void onExitStart() {
            }

            @Override
            protected void onExit() {
            }

            @Override
            protected void onActionChange(PossessionInteractionState.Action action) {
            }
        };
        Method initializeInput = PossessionInteractionState.class.getDeclaredMethod("initializeInput");
        initializeInput.setAccessible(true);
        initializeInput.invoke(state);
        Field inputListener = PossessionInteractionState.class.getDeclaredField("inputListener");
        inputListener.setAccessible(true);

        ((RawInputListener) inputListener.get(state)).onMouseMotionEvent(new MouseMotionEvent(10, 20, 1, 1, 0, 0));

        assertEquals(0, Vector2f.ZERO.x);
        assertEquals(0, Vector2f.ZERO.y);
    }
}
