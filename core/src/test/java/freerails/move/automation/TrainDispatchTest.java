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

package freerails.move.automation;

import freerails.model.MapFixtureFactory2;
import freerails.model.game.Rules;
import freerails.model.map.PathOnTiles;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.track.TrackSection;
import freerails.model.train.Train;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.move.TestConstruction;
import freerails.move.game.AdvanceClockMove;
import freerails.move.generator.BuildTrackMoveGenerator;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the trains of all players contend for track. The first player has a line from (10, 10)
 * to (30, 10) with a station at each end. The second player has stations at (9, 17) and (31, 17),
 * whose tracks join that line at (16, 10) and (24, 10).
 */
public class TrainDispatchTest {

    private static final IntPoint2D JUNCTION = new IntPoint2D(16, 10);

    private World world;
    private Player first;
    private Player second;

    /**
     * Builds the two railroads.
     *
     * @param trackType the track type of the first player's line
     */
    private void build(String trackType) {
        world = MapFixtureFactory2.getCopy(new Rules(true, false));
        first = world.getPlayer(0);
        second = world.getPlayer(1);
        int type = TestConstruction.trackTypeId(world, trackType);
        for (int x = 10; x < 30; x++) {
            apply(new BuildTrackMoveGenerator(new IntPoint2D(x, 10), TileTransition.EAST, type, type, first)
                    .generate(world));
        }
        check(TestConstruction.buildTerminal(world, first, new IntPoint2D(10, 10)));
        check(TestConstruction.buildTerminal(world, first, new IntPoint2D(30, 10)));

        TileTransition[] track = new TileTransition[7];
        Arrays.fill(track, TileTransition.NORTH_EAST);
        check(TestConstruction.buildTrack(world, second, new IntPoint2D(9, 17), track));
        Arrays.fill(track, TileTransition.NORTH_WEST);
        check(TestConstruction.buildTrack(world, second, new IntPoint2D(31, 17), track));
        check(TestConstruction.buildTerminal(world, second, new IntPoint2D(9, 17)));
        check(TestConstruction.buildTerminal(world, second, new IntPoint2D(31, 17)));
    }

    private static void check(MoveStatus status) {
        assertTrue(status.isSuccess(), status.getMessage());
    }

    private void apply(Move move) {
        check(move.applicable(world));
        move.apply(world);
    }

    /**
     * Adds a train that stands still.
     *
     * @param player the owner
     * @param location where it stands
     * @param target the index of the station it goes to first: 0 in the west, 1 in the east
     */
    private void addTrain(Player player, IntPoint2D location, int target) {
        addTrain(player, location, target, false);
    }

    /**
     * Adds a train that stands still.
     *
     * @param player the owner
     * @param location where it stands
     * @param target the index of the station it goes to first
     * @param priority whether it has priority
     */
    private void addTrain(Player player, IntPoint2D location, int target, boolean priority) {
        ScheduleState schedule = new ScheduleState().addOrder(TrainOrder.keepConsist(0))
                .addOrder(TrainOrder.keepConsist(1)).setOrderToGoto(target).withPriority(priority);
        int engineId = world.getEngines().iterator().next().getId();
        apply(new BuildTrainMoves(engineId, List.of(0, 0), location, player, schedule).createMove(world));
    }

    /** Advances the clock and the trains by one tick. */
    private void tick() {
        apply(new AdvanceClockMove(Player.AUTHORITATIVE));
        TrainDispatch.advanceTrains(world, this::apply);
    }

    /**
     * Returns whether a train moves in its last motion, which may begin within the current tick.
     *
     * @param player the owner
     * @param trainId the id of the train
     * @return whether it moves
     */
    private boolean isMoving(Player player, int trainId) {
        return world.getTrain(player, trainId).getLastMotion().getSpeedAtEnd() != 0;
    }

    /**
     * Returns the section that a train entered last.
     *
     * @param train the train
     * @return the section at its front
     */
    private static TrackSection front(Train train) {
        PathOnTiles path = train.getLastMotion().getPath();
        IntPoint2D tile = path.getStart();
        for (int i = 0; i < path.steps() - 1; i++) {
            tile = TileTransition.move(tile, path.getStep(i));
        }
        return new TrackSection(path.getStep(path.steps() - 1), tile);
    }

    /** Tests that of two players' trains with the same id only one enters single track, and the other follows. */
    @Test
    public void testTrainWaitsForAnotherPlayersTrain() {
        build("standard track");
        addTrain(first, JUNCTION, 1);
        addTrain(second, JUNCTION, 1);

        tick();

        assertTrue(isMoving(first, 0) != isMoving(second, 0));
        Player waiting = isMoving(first, 0) ? second : first;
        int ticks = 0;
        while (!isMoving(waiting, 0)) {
            tick();
            assertTrue(++ticks < 1000, "The train never goes on.");
        }
        assertTrue(ticks > 0);
    }

    /** Tests that two trains of the same player do not enter single track in the same update. */
    @Test
    public void testTrainsOfOnePlayerStartOneAfterTheOther() {
        build("standard track");
        addTrain(first, JUNCTION, 1);
        addTrain(first, JUNCTION, 1);

        tick();

        assertTrue(isMoving(first, 0));
        assertFalse(isMoving(first, 1));
    }

    /** Tests that double track carries the trains of two players at once, but not a third one. */
    @Test
    public void testDoubleTrackCarriesTwoTrains() {
        build("double track");
        // West of the junction, where all track is double.
        IntPoint2D location = new IntPoint2D(13, 10);
        addTrain(first, location, 1);
        addTrain(second, location, 1);
        addTrain(second, location, 1);

        tick();

        int moving = (isMoving(first, 0) ? 1 : 0) + (isMoving(second, 0) ? 1 : 0) + (isMoving(second, 1) ? 1 : 0);
        assertEquals(2, moving);
    }

    /** Tests that of two waiting trains the one with priority goes first, whoever's turn it is. */
    @Test
    public void testPriorityGoesBeforeAnotherPlayersTrain() {
        for (int ticks = 0; ticks < 8; ticks++) {
            build("standard track");
            for (int i = 0; i < ticks; i++) {
                tick();
            }
            addTrain(first, JUNCTION, 1);
            addTrain(second, JUNCTION, 1, true);

            tick();

            assertFalse(isMoving(first, 0));
            assertTrue(isMoving(second, 0));
        }
    }

    /** Tests that a waiting train with priority goes before a moving one, which otherwise goes first. */
    @Test
    public void testPriorityGoesBeforeMovingTrain() {
        // A train built at the junction stands on the branch from the west, with its front here.
        IntPoint2D meeting = new IntPoint2D(14, 12);
        for (boolean priority : new boolean[]{false, true}) {
            build("standard track");
            addTrain(second, new IntPoint2D(9, 17), 1);
            while (!arrivesInNextTick(second, meeting)) {
                tick();
            }
            addTrain(first, JUNCTION, 1, priority);
            assertEquals(meeting, world.getTrain(first, 0).getLastMotion().getFinalPosition().getLocation());

            tick();

            assertEquals(!priority, isMoving(second, 0));
            assertEquals(priority, isMoving(first, 0));
        }
    }

    /**
     * Returns whether a player's first train is moving and reaches a tile in the next tick.
     *
     * @param player the owner
     * @param tile the tile
     * @return whether it arrives
     */
    private boolean arrivesInNextTick(Player player, IntPoint2D tile) {
        TrainMotion motion = world.getTrain(player, 0).getLastMotion();
        return isMoving(player, 0) && motion.getFinalPosition().getLocation().equals(tile)
                && Math.floor(motion.getStartTime() + motion.getDuration())
                <= world.getClock().getCurrentTime().ticks() + 1;
    }

    /** Tests that two trains with priority take turns like others. */
    @Test
    public void testTrainsWithPriorityTakeTurns() {
        int firstWins = 0;
        for (int ticks = 0; ticks < 8; ticks++) {
            build("standard track");
            for (int i = 0; i < ticks; i++) {
                tick();
            }
            addTrain(first, JUNCTION, 1, true);
            addTrain(second, JUNCTION, 1, true);
            tick();
            assertTrue(isMoving(first, 0) != isMoving(second, 0));
            firstWins += isMoving(first, 0) ? 1 : 0;
        }
        assertEquals(4, firstWins);
    }

    /** Tests that trains going both ways never share a single track section and always reach their stations. */
    @Test
    public void testBusySharedTrack() {
        build("standard track");
        addTrain(first, new IntPoint2D(10, 10), 1);
        addTrain(first, new IntPoint2D(30, 10), 0);
        addTrain(second, new IntPoint2D(9, 17), 1);
        addTrain(second, new IntPoint2D(31, 17), 0);
        Map<List<Integer>, Integer> targets = new HashMap<>();
        Map<List<Integer>, Integer> arrivals = new HashMap<>();
        boolean waited = false;

        for (int i = 0; i < 20_000; i++) {
            tick();
            Set<TrackSection> fronts = new HashSet<>();
            for (Player player : List.of(first, second)) {
                for (Train train : world.getTrains(player)) {
                    if (isMoving(player, train.getId())) {
                        assertTrue(fronts.add(front(train)), "Two trains entered " + front(train));
                    } else if (!isAtStation(player, train)) {
                        waited = true;
                    }
                    List<Integer> key = List.of(player.getId(), train.getId());
                    int target = train.getSchedule().getCurrentOrderIndex();
                    Integer previous = targets.put(key, target);
                    if (previous != null && previous != target) {
                        arrivals.merge(key, 1, Integer::sum);
                    }
                }
            }
        }

        assertTrue(waited, "The trains never met.");
        assertEquals(4, arrivals.size(), arrivals.toString());
        assertTrue(arrivals.values().stream().allMatch(count -> count >= 5), arrivals.toString());
    }

    private boolean isAtStation(Player player, Train train) {
        IntPoint2D location = train.getLocation(world.getClock().getCurrentTime());
        return world.getStations(player).stream().anyMatch(station -> station.getLocation().equals(location));
    }

    /** Tests that everyone comes first equally often, and before any other player in half of the ticks. */
    @Test
    public void testPlayersTakeTurns() {
        List<Player> players = List.of(new Player(0, "a"), new Player(1, "b"), new Player(2, "c"));
        int[] timesFirst = new int[3];
        int[][] timesBefore = new int[3][3];
        for (int ticks = 0; ticks < 6; ticks++) {
            List<Player> order = TrainDispatch.inTurn(players, ticks);
            assertEquals(new HashSet<>(players), new HashSet<>(order));
            timesFirst[order.getFirst().getId()]++;
            for (int i = 0; i < 3; i++) {
                for (int j = i + 1; j < 3; j++) {
                    timesBefore[order.get(i).getId()][order.get(j).getId()]++;
                }
            }
        }
        assertEquals(Arrays.toString(new int[]{2, 2, 2}), Arrays.toString(timesFirst));
        assertEquals("[[0, 3, 3], [3, 0, 3], [3, 3, 0]]", Arrays.deepToString(timesBefore));
        assertEquals(new ArrayList<>(), TrainDispatch.inTurn(List.of(), 3));
    }
}
