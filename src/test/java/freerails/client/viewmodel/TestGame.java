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

package freerails.client.viewmodel;

import freerails.client.concurrent.GameExecutor;
import freerails.client.concurrent.UiExecutor;
import freerails.client.service.construction.BuildSettings;
import freerails.client.service.construction.StationBuilder;
import freerails.client.service.construction.TrackBuilder;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.session.TestGameSessions;
import freerails.client.session.TestGameSessions.LocalGameSession;
import freerails.model.MapFixtureFactory2;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.automation.BuildTrainMoves;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A game for view model tests: a fixture world with track from (10, 10) to (30, 10), three
 * terminals at (10, 10), (20, 10), and (30, 10), and train 0 with two stops. The game executor
 * and the user interface thread run tasks at once, and the errors are collected.
 */
public final class TestGame {

    /** Runs game tasks at once. */
    public static final GameExecutor GAME = Runnable::run;
    /** Runs user interface tasks at once. */
    public static final UiExecutor UI = Runnable::run;

    /** The world. */
    public final World world;
    /** The local player. */
    public final Player player;
    /** The session. */
    public final LocalGameSession session;
    /** The game actions. */
    public final GameActions actions;
    /** The game queries. */
    public final GameQueries queries;
    /** The errors shown to the player. */
    public final List<String> errors = new ArrayList<>();

    /**
     * Builds the game.
     */
    public TestGame() {
        world = MapFixtureFactory2.getCopy();
        player = world.getPlayer(0);
        session = TestGameSessions.create(world, player);
        actions = new GameActions(session, GAME);
        queries = new GameQueries(session, GAME);

        TrackBuilder trackBuilder = new TrackBuilder(session, BuildSettings.forWorld(world));
        StationBuilder stationBuilder = new StationBuilder(session);
        stationBuilder.setStationType(stationBuilder.getTrackTypeID("terminal"));
        TileTransition[] track = new TileTransition[20];
        Arrays.fill(track, TileTransition.EAST);
        check(trackBuilder.buildTrack(new IntPoint2D(10, 10), track).isSuccess());
        check(stationBuilder.buildStation(new IntPoint2D(10, 10)).isSuccess());
        check(stationBuilder.buildStation(new IntPoint2D(20, 10)).isSuccess());
        check(stationBuilder.buildStation(new IntPoint2D(30, 10)).isSuccess());

        ScheduleState schedule = new ScheduleState()
                .addOrder(TrainOrder.keepConsist(2))
                .addOrder(TrainOrder.keepConsist(0));
        int engineId = world.getEngines().iterator().next().getId();
        Move addTrain = new BuildTrainMoves(engineId, Arrays.asList(0, 0), new IntPoint2D(10, 10), player,
                schedule).createMove(world);
        check(addTrain.applicable(world).isSuccess());
        addTrain.apply(world);
    }

    /**
     * Fails if a step of the set up failed.
     *
     * @param success whether the step succeeded
     */
    private static void check(boolean success) {
        if (!success) {
            throw new IllegalStateException("The test game could not be built.");
        }
    }
}
