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

package freerails.move.map;

import freerails.move.generator.TrackMoves;
import freerails.model.game.Rules;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.station.Station;
import freerails.model.train.Train;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.player.Player;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.station.RemoveStationMove;
import freerails.move.MoveStatus;
import freerails.move.train.UpdateTrainMove;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import freerails.model.economy.transaction.BondItemTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that station track is only removed together with its station.
 */
public class DemolishStationMoveTest {

    private static final IntPoint2D TRACK_START = new IntPoint2D(10, 10);
    private static final IntPoint2D STATION_LOCATION = TileTransition.EAST.createRelocatedPoint(TRACK_START);
    private static final String INCOMPLETE_SCHEDULES =
            "A station removal must remove the station from every schedule that stops at it.";

    private final Player owner = WorldGenerator.TEST_PLAYER;
    private final Player other = new Player(1, "other player");
    private World world;
    private int stationId;
    private int trainId;
    private ChangeTrackPieceMove stationTrackRemoval;

    /**
     * Creates the default fixture, in which other players' track may not be removed.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        createWorld(new Rules(true, false, false));
    }

    /**
     * Builds one track segment for the owner, turns its end into a station, and adds
     * an owner train that stops at the station.
     * @param rules the game rules
     */
    private void createWorld(Rules rules) {
        world = WorldGenerator.defaultWorld(rules);
        world.addPlayer(owner);
        world.addPlayer(other);
        world.addTransaction(owner, BondItemTransaction.issueBond(5, world.getClock().getCurrentTime()));

        TrackType trackType = world.getTrackTypes().stream()
                .filter(type -> !type.isStation())
                .findFirst()
                .orElseThrow();
        assertApplied(TrackMoves.buildTrack(
                TRACK_START, TileTransition.EAST, trackType, trackType, world, owner));

        TrackType stationType = world.getTrackTypes().stream()
                .filter(TrackType::isStation)
                .findFirst()
                .orElseThrow();
        stationId = world.allocateStationId(owner);
        assertApplied(new BuildStationMoveGenerator(STATION_LOCATION, stationType.getId(), owner).generate(world));

        // The train's second stop, elsewhere.
        world.addStation(owner, new Station(stationId + 1, new IntPoint2D(30, 30), "Elsewhere",
                CargoBatchBundle.EMPTY));

        int engineId = world.getEngines().iterator().next().getId();
        trainId = world.allocateTrainId(owner);
        Train train = new Train(trainId, engineId);
        train.setSchedule(schedule(stationId, stationId + 1));
        world.addTrain(owner, train);

        stationTrackRemoval = new ChangeTrackPieceMove(owner,
                world.getTile(STATION_LOCATION).trackPiece(), null, STATION_LOCATION);
    }

    /**
     * A plain track change must not remove station track.
     */
    @Test
    public void testPlainTrackChangeCannotRemoveStationTrack() {
        assertRefused(stationTrackRemoval, "Station track can only be removed together with its station.");
    }

    /**
     * A pair of plain track changes must not remove station track either.
     */
    @Test
    public void testPlainTrackPairCannotRemoveStationTrack() {
        ChangeTrackPieceMove trackStartRemoval = new ChangeTrackPieceMove(owner,
                world.getTile(TRACK_START).trackPiece(), null, TRACK_START);
        assertRefused(new CompositeMove(List.of(trackStartRemoval, stationTrackRemoval)),
                "Station track can only be removed together with its station.");
    }

    /**
     * The generated station removal removes track, station, and schedule stops.
     */
    @Test
    public void testGeneratedStationRemovalIsApplied() {
        Move removal = TrackMoves.demolishStation(stationTrackRemoval, world, owner);
        assertApplicable(removal);
        removal.apply(world);

        assertNull(world.getTile(STATION_LOCATION).trackPiece());
        assertEquals(List.of(stationId + 1),
                world.getStations(owner).stream().map(Station::getId).toList());
        assertEquals(schedule(stationId + 1), world.getTrain(owner, trainId).getSchedule());
    }

    /**
     * A station removal must update every schedule that stops at the station.
     */
    @Test
    public void testMissingScheduleUpdateIsRefused() {
        assertRefused(new DemolishStationMove(
                stationTrackRemoval, new RemoveStationMove(owner, stationId), List.of()), INCOMPLETE_SCHEDULES);
    }

    /**
     * A station removal must set the schedule without the removed station.
     */
    @Test
    public void testWrongScheduleUpdateIsRefused() {
        // The stops exist, but the removed station is still one of them.
        UpdateTrainMove wrongUpdate = new UpdateTrainMove(owner, trainId, null, null,
                schedule(stationId + 1, stationId));
        assertRefused(new DemolishStationMove(
                stationTrackRemoval, new RemoveStationMove(owner, stationId), List.of(wrongUpdate)),
                INCOMPLETE_SCHEDULES);
    }

    /**
     * A station removal must not change more than the schedules.
     */
    @Test
    public void testScheduleUpdateWithOtherChangesIsRefused() {
        UpdateTrainMove update = new UpdateTrainMove(owner, trainId, null, List.of(), schedule(stationId + 1));
        assertRefused(new DemolishStationMove(
                stationTrackRemoval, new RemoveStationMove(owner, stationId), List.of(update)),
                "A station removal may only update the schedules of the owner's trains.");
    }

    /**
     * A station removal must remove the station at the removed station track.
     */
    @Test
    public void testWrongStationIsRefused() {
        int otherStationId = stationId + 1;
        assertRefused(new DemolishStationMove(
                stationTrackRemoval, new RemoveStationMove(owner, otherStationId), List.of(scheduleUpdate())),
                "The removed station must be at the removed station track.");
    }

    /**
     * A station removal must remove the station of the track owner.
     */
    @Test
    public void testOtherPlayersStationIsRefused() {
        world.addStation(other, new Station(stationId, STATION_LOCATION, "Other", CargoBatchBundle.EMPTY));
        assertRefused(new DemolishStationMove(
                stationTrackRemoval, new RemoveStationMove(other, stationId), List.of()),
                "The removed station must belong to the owner of the station track.");
    }

    /** A station removal must remove the track of a station. */
    @Test
    public void testOtherTrackIsRefused() {
        ChangeTrackPieceMove trackRemoval = new ChangeTrackPieceMove(owner,
                world.getTile(TRACK_START).trackPiece(), null, TRACK_START);
        assertRefused(new DemolishStationMove(
                trackRemoval, new RemoveStationMove(owner, stationId), List.of(scheduleUpdate())),
                "A station removal must remove station track.");
    }

    /** A station removal must update each schedule only once. */
    @Test
    public void testRepeatedScheduleUpdateIsRefused() {
        assertRefused(new DemolishStationMove(stationTrackRemoval, new RemoveStationMove(owner, stationId),
                List.of(scheduleUpdate(), scheduleUpdate())),
                "A station removal may only update the schedules of the owner's trains.");
    }

    /** A station removal must not change the schedules of trains that do not stop at the station. */
    @Test
    public void testUpdateOfAnUnaffectedTrainIsRefused() {
        int unaffectedId = world.allocateTrainId(owner);
        Train unaffected = new Train(unaffectedId, world.getEngines().iterator().next().getId());
        unaffected.setSchedule(schedule(stationId + 1));
        world.addTrain(owner, unaffected);
        UpdateTrainMove update = new UpdateTrainMove(owner, unaffectedId, null, null,
                schedule(stationId + 1, stationId + 1));
        assertRefused(new DemolishStationMove(stationTrackRemoval, new RemoveStationMove(owner, stationId),
                List.of(scheduleUpdate(), update)),
                "A station removal may only update trains that stop at the station.");

        // Without that update, the removal is allowed and leaves the train alone.
        Move removal = new DemolishStationMove(stationTrackRemoval, new RemoveStationMove(owner, stationId),
                List.of(scheduleUpdate()));
        assertApplied(removal);
        assertEquals(schedule(stationId + 1), world.getTrain(owner, unaffectedId).getSchedule());
        assertFalse(removal.applicable(world).isSuccess(), "The station can only be removed once.");
    }

    /**
     * Another player may not remove a station when other players' track may not be removed.
     */
    @Test
    public void testOtherPlayerCannotRemoveStationWhenRulesForbidIt() {
        assertRefused(stationRemovalBy(other), "Only the owner may remove a station.");
    }

    /**
     * Another player may not remove a station even when other players' track may be removed.
     */
    @Test
    public void testOtherPlayerCannotRemoveStationWhenRulesAllowRemovingTrack() {
        createWorld(new Rules(true, false, true));
        assertRefused(stationRemovalBy(other), "Only the owner may remove a station.");
    }

    /**
     * Another player may not build a station on the owner's track, even when
     * connecting to other players' track is allowed.
     */
    @Test
    public void testOtherPlayerCannotBuildStationOnTrack() {
        TrackType stationType = world.getTrackTypes().stream().filter(TrackType::isStation).findFirst().orElseThrow();
        Move addStation = new BuildStationMoveGenerator(TRACK_START, stationType.getId(), other).generate(world);

        MoveStatus status = addStation.applicable(world);
        assertEquals("Not allowed to change the track type of another player's track.", status.getMessage());
        assertEquals(owner.getId(), world.getTile(TRACK_START).trackPiece().playerId());
    }

    /**
     * Builds the owner's track and station removal, made by the supplied player.
     * @param player the player submitting the removal
     * @return the track removal move
     */
    private CompositeMove stationRemovalBy(Player player) {
        // The submitting player owns the other tile, so only the station half is someone else's track.
        TerrainTile start = world.getTile(TRACK_START);
        TrackPiece startTrack = start.trackPiece();
        world.setTile(TRACK_START, new TerrainTile(start.terrainTypeId(),
                new TrackPiece(startTrack.trackConfiguration(), startTrack.trackType(), player.getId())));
        ChangeTrackPieceMove trackStartRemoval = new ChangeTrackPieceMove(player,
                world.getTile(TRACK_START).trackPiece(), null, TRACK_START);
        ChangeTrackPieceMove stationChange = new ChangeTrackPieceMove(player,
                stationTrackRemoval.trackPieceBefore(), null, STATION_LOCATION);
        DemolishStationMove stationRemoval =
                TrackMoves.demolishStation(stationChange, world, owner);
        return new CompositeMove(List.of(trackStartRemoval, stationRemoval));
    }

    /**
     * @return the correct schedule update of the owner's train
     */
    private UpdateTrainMove scheduleUpdate() {
        return new UpdateTrainMove(owner, trainId, null, null,
                new ScheduleState(world.getTrain(owner, trainId).getSchedule()).removeAllStopsAtStation(stationId));
    }

    /**
     * Creates a schedule that stops at the given stations in order.
     * @param stationIds the station identifiers
     * @return the schedule
     */
    private static UnmodifiableSchedule schedule(int... stationIds) {
        ScheduleState schedule = new ScheduleState();
        for (int id : stationIds) {
            schedule = schedule.addOrder(TrainOrder.autoConsist(id));
        }
        return schedule;
    }

    /**
     * Asserts that a move is applicable.
     * @param move the move
     */
    private void assertApplicable(Move move) {
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess(), status.getMessage());
    }

    /**
     * Asserts that a set up move is applicable and applies it.
     * @param move the move
     */
    private void assertApplied(Move move) {
        assertApplicable(move);
        move.apply(world);
    }

    /**
     * Asserts that a move is refused with the supplied reason and leaves the station in place.
     * @param move the move
     * @param message the expected reason
     */
    private void assertRefused(Move move, String message) {
        MoveStatus status = move.applicable(world);
        assertFalse(status.isSuccess());
        assertEquals(message, status.getMessage());
        assertTrue(world.getStations(owner).stream().anyMatch(station -> station.getId() == stationId));
    }
}
