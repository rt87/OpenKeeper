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
package toniarts.openkeeper.utils;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.DoubleAdder;
import org.junit.jupiter.api.Test;
import toniarts.openkeeper.game.data.GameTimer;
import toniarts.openkeeper.game.data.Settings;
import toniarts.openkeeper.game.logic.IGameLogicUpdatable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The game speed of the game loop: more ticks a second, the tick stays as long
 */
class GameLoopSpeedTest {

    private static final long NOMINAL_RATE = TimeUnit.MILLISECONDS.toNanos(20);

    @Test
    void speedScalesTheTimeBetweenTheTicks() {
        assertEquals(NOMINAL_RATE, GameLoop.scaledUpdateRate(NOMINAL_RATE, 1.0));
        assertEquals(NOMINAL_RATE / 2, GameLoop.scaledUpdateRate(NOMINAL_RATE, 2.0));
        assertEquals(NOMINAL_RATE * 4, GameLoop.scaledUpdateRate(NOMINAL_RATE, 0.25));
    }

    @Test
    void anUnusableSpeedIsTheNormalSpeed() {
        for (double speed : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertEquals(1.0, GameLoop.sanitizeSpeed(speed), "speed " + speed);
        }
        assertEquals(3.0, GameLoop.sanitizeSpeed(3.0));
    }

    @Test
    void settingsKeepTheGameSpeedInTheRangeOfTheSlider() {
        assertEquals(0.25f, Settings.clampGameSpeed(0f));
        assertEquals(0.25f, Settings.clampGameSpeed(-3f));
        assertEquals(4f, Settings.clampGameSpeed(100f));
        assertEquals(2f, Settings.clampGameSpeed(2f));
        assertEquals(1f, Settings.clampGameSpeed(Float.NaN));
    }

    @Test
    void doubleSpeedRunsTwiceTheTicksWithTheSameTickLength() throws InterruptedException {
        Run normal = run(1.0, 600);
        Run fast = run(2.0, 600);

        double ratio = (double) fast.ticks / normal.ticks;
        assertTrue(ratio > 1.5 && ratio < 2.5, "ticks " + normal.ticks + " at speed 1, " + fast.ticks + " at speed 2");

        // The tick is the nominal one, not the double of that
        double nominal = NOMINAL_RATE / 1e9;
        assertEquals(nominal, normal.meanTpf(), nominal * 0.5);
        assertEquals(nominal, fast.meanTpf(), nominal * 0.5);
    }

    @Test
    void speedChangesWhileRunningWithoutAJump() throws InterruptedException {
        double[] speed = {1.0};
        Run run = new Run();
        GameLoop loop = new GameLoop(run, NOMINAL_RATE, "Test", () -> speed[0]);
        loop.start();
        Thread.sleep(300);
        speed[0] = 4.0;
        Thread.sleep(300);
        speed[0] = 0.25;
        Thread.sleep(300);
        loop.stop();

        // No burst of catching up ticks, and none of them is longer than a few nominal ones
        assertTrue(run.maxTpf < NOMINAL_RATE / 1e9 * 20, "longest tick " + run.maxTpf);
        // Game time passed: 0.3 s * (1 + 4 + 0.25), give or take
        assertEquals(0.3 * 5.25, run.totalTpf.sum(), 0.6);
    }

    /**
     * A level logic loop, 4 ticks a second like the first level, drives the game timer: at speed 2 the game time
     * runs twice as fast as the wall clock
     */
    @Test
    void gameTimeRunsAtTheGameSpeedOnALevelTickRate() throws InterruptedException {
        for (double speed : new double[]{1.0, 2.0}) {
            GameTimer timer = new GameTimer();
            timer.initialize();
            Run run = new Run() {

                @Override
                public void processTick(float tpf) {
                    super.processTick(tpf);
                    timer.update(tpf);
                }
            };
            GameLoop loop = new GameLoop(run, TimeUnit.SECONDS.toNanos(1) / 4, "Logic", () -> speed);
            loop.start();
            Thread.sleep(2000);
            loop.stop();

            assertEquals(2.0 * speed, timer.getTime(), 0.6, "game seconds in 2 wall seconds at speed " + speed);
            assertEquals(8 * speed, run.ticks, 3, "ticks in 2 wall seconds at speed " + speed);
        }
    }

    private static Run run(double speed, long millis) throws InterruptedException {
        Run run = new Run();
        GameLoop loop = new GameLoop(run, NOMINAL_RATE, "Test", () -> speed);
        loop.start();
        Thread.sleep(millis);
        loop.stop();
        return run;
    }

    private static class Run implements IGameLogicUpdatable {

        private volatile int ticks;
        private final AtomicInteger counter = new AtomicInteger();
        private final DoubleAdder totalTpf = new DoubleAdder();
        private volatile double maxTpf;

        @Override
        public void start() {
        }

        @Override
        public void stop() {
            ticks = counter.get();
        }

        @Override
        public void processTick(float tpf) {
            counter.incrementAndGet();
            totalTpf.add(tpf);
            maxTpf = Math.max(maxTpf, tpf);
        }

        double meanTpf() {
            return totalTpf.sum() / ticks;
        }
    }
}
