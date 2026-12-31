/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.service.game;

import freerails.client.session.GameSession;
import freerails.client.session.TestGameSessions;
import freerails.client.session.TestGameSessions.LocalGameSession;
import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveStatus;
import freerails.network.message.CommandToServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests how {@link GameActions} pauses and resumes the game.
 */
public class GameActionsTest {

    private SwitchingSession session;
    private GameActions actions;

    /**
     * Starts a game that is paused, as every new or loaded game is.
     */
    @BeforeEach
    protected void setUp() {
        session = new SwitchingSession();
        session.startGame();
        actions = new GameActions(session, Runnable::run);
    }

    /**
     * Tests that a game that started paused resumes at the first speed.
     */
    @Test
    public void testGameThatStartedPausedResumesSlowly() {
        assertTrue(actions.togglePause().join().isSuccess());
        assertEquals(Speed.SLOW, speed());
    }

    /**
     * Tests that a paused game resumes at the speed it had, whether it was paused with the pause
     * key or by choosing the paused speed.
     */
    @Test
    public void testPausedGameResumesAtItsSpeed() {
        actions.setSpeed(Speed.FAST).join();
        actions.togglePause().join();
        assertEquals(Speed.PAUSE, speed());
        actions.togglePause().join();
        assertEquals(Speed.FAST, speed());

        actions.setSpeed(Speed.MODERATE).join();
        actions.setSpeed(Speed.PAUSE).join();
        actions.togglePause().join();
        assertEquals(Speed.MODERATE, speed());
    }

    /**
     * Tests that the speed before a pause is forgotten with a new game, which starts paused.
     */
    @Test
    public void testNewGameResumesSlowlyAgain() {
        actions.setSpeed(Speed.FAST).join();
        actions.togglePause().join();

        session.startGame();
        actions.togglePause().join();
        assertEquals(Speed.SLOW, speed());
    }

    private Speed speed() {
        return session.getWorld().getSpeed();
    }

    /**
     * A session whose game, and with it the world object, can be replaced by a new one.
     */
    private static final class SwitchingSession implements GameSession {

        private LocalGameSession current;

        /**
         * Starts a new, paused game.
         */
        void startGame() {
            World world = MapFixtureFactory2.getCopy();
            world.setSpeed(Speed.PAUSE);
            current = TestGameSessions.create(world, world.getPlayer(0));
        }

        @Override
        public void sendCommand(CommandToServer message) {
            current.sendCommand(message);
        }

        @Override
        public boolean isHost() {
            return current.isHost();
        }

        @Override
        public MoveStatus applyMove(Move move) {
            return current.applyMove(move);
        }

        @Override
        public MoveStatus applyMoveGenerator(MoveGenerator moveGenerator) {
            return current.applyMoveGenerator(moveGenerator);
        }

        @Override
        public MoveStatus tryMove(Move move) {
            return current.tryMove(move);
        }

        @Override
        public UnmodifiableWorld getWorld() {
            return current.getWorld();
        }

        @Override
        public Player getPlayer() {
            return current.getPlayer();
        }
    }
}
