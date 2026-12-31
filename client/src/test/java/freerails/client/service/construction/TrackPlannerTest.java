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

/*
 *
 */
package freerails.client.service.construction;

import freerails.client.format.MoneyFormatter;
import freerails.model.economy.Money;
import freerails.client.session.GameSession;
import freerails.client.session.TestGameSessions;
import freerails.model.MapFixtureFactory2;
import freerails.model.construction.BuildTrackStrategy;
import freerails.model.track.TrackType;
import freerails.client.session.MoveExecutor;
import freerails.client.session.SimpleMoveExecutor;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.World;
import freerails.model.player.Player;
import freerails.model.game.Rules;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackPiece;
import freerails.move.MoveStatus;
import freerails.move.TestConstruction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test for TrackPlanner.
 */

public class TrackPlannerTest {

    private World world;
    private GameSession gameSession;
    private TrackPlanner trackPlanner;
    private TrackBuilder trackBuilder;
    private BuildSettings settings;
    /** The cursor tile, where planned track starts. */
    private IntPoint2D cursor = IntPoint2D.ZERO;
    /** The last message the planner showed at the cursor. */
    private String cursorMessage;
    /** The track changes the planner reported. */
    private final List<TrackChange> trackChanges = new ArrayList<>();
    private int singleTrackRuleID = -1;
    private int doubleTrackRuleID = -1;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        gameSession = TestGameSessions.create(world, player);
        settings = BuildSettings.forWorld(world);
        trackPlanner = new TrackPlanner(world, gameSession, settings, message -> cursorMessage = message, trackChanges::add);
        MoveExecutor executor = new SimpleMoveExecutor(world, player);
        trackBuilder = new TrackBuilder(executor, settings);

        for (TrackType trackType: world.getTrackTypes()) {
            if (trackType.getName().equals("standard track")) {
                singleTrackRuleID = trackType.getId();
            }
            if (trackType.getName().equals("double track")) {
                doubleTrackRuleID = trackType.getId();
            }
        }
        assertFalse(singleTrackRuleID == -1);
        assertFalse(doubleTrackRuleID == -1);
    }

    /**
     * Tests build track behavior.
     */
    @Test
    public void testBuildTrack() {
        cursor = new IntPoint2D(10, 10);
        IntPoint2D to = new IntPoint2D(20, 10);
        trackPlanner.setProposedTrack(cursor, to);
        completeSearch();
        assertTrue(trackPlanner.isBuildTrackSuccessful());

        // See if any track has actually been built.
        TerrainTile tile = world.getTile(new IntPoint2D(10, 10));
        assertFalse(tile.hasTrack());
        trackPlanner.buildPlanned(cursor, trackBuilder);
        tile = world.getTile(new IntPoint2D(10, 10));
        assertTrue(tile.hasTrack());
        tile = world.getTile(new IntPoint2D(20, 10));
        assertTrue(tile.hasTrack());
        assertEquals(List.of(TrackChange.BUILT), trackChanges);
    }

    /**
     * Tests that the cost shown with the preview, of which the right-of-way is a part, is what
     * the player pays across clear terrain, hills, and a river, and that the refund shown for
     * removing the track is what the player gets.
     */
    @Test
    public void testShownPriceIsWhatIsCharged() {
        Player player = world.getPlayer(0);
        world.setTile(new IntPoint2D(12, 10), new TerrainTile(terrainId("Hills")));
        world.setTile(new IntPoint2D(15, 10), new TerrainTile(terrainId("River")));
        cursor = new IntPoint2D(10, 10);
        IntPoint2D to = new IntPoint2D(20, 10);

        trackPlanner.setProposedTrack(cursor, to);
        completeSearch();
        String shown = cursorMessage;
        assertTrue(shown.contains(" (right-of-way "), shown);
        long before = world.getCurrentBalance(player).amount();
        trackPlanner.buildPlanned(cursor, trackBuilder);
        long paid = before - world.getCurrentBalance(player).amount();
        assertTrue(paid > 0);
        assertTrue(shown.startsWith("Cost: " + MoneyFormatter.format(new Money(paid)) + " ("), shown);
        assertEquals("", cursorMessage);

        settings.setMode(BuildMode.REMOVE_TRACK);
        trackPlanner.setProposedTrack(cursor, to);
        completeSearch();
        shown = cursorMessage;
        before = world.getCurrentBalance(player).amount();
        trackPlanner.buildPlanned(cursor, trackBuilder);
        long refund = world.getCurrentBalance(player).amount() - before;
        assertTrue(refund > 0);
        assertEquals("Refund: " + MoneyFormatter.format(new Money(refund)), shown);
    }

    /** Tests that dropping the plan removes its price from the cursor. */
    @Test
    public void testPriceDisappearsWithThePlan() {
        cursor = new IntPoint2D(10, 10);
        trackPlanner.setProposedTrack(cursor, new IntPoint2D(13, 10));
        completeSearch();
        assertTrue(cursorMessage.startsWith("Cost: "), cursorMessage);
        trackPlanner.hide();
        assertEquals("", cursorMessage);
    }

    private int terrainId(String name) {
        return world.getTerrains().stream().filter(terrain -> terrain.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    /**
     * Tests upgrade track behavior.
     */
    @Test
    public void testUpgradeTrack() {
        // Build the track.
        testBuildTrack();

        // Change the strategy.
        BuildTrackStrategy buildTrackStrategy = BuildTrackStrategy.getSingleRuleInstance(doubleTrackRuleID, gameSession.getWorld());

        settings.setTrackStrategy(buildTrackStrategy);
        settings.setMode(BuildMode.UPGRADE_TRACK);

        // Upgrade part of the track.
        cursor = new IntPoint2D(15, 10);
        trackPlanner.setProposedTrack(cursor, new IntPoint2D(20, 10));
        completeSearch();
        assertTrue(trackPlanner.isBuildTrackSuccessful());

        trackPlanner.buildPlanned(cursor, trackBuilder);

        TerrainTile tile = world.getTile(new IntPoint2D(10, 10));
        assertEquals(singleTrackRuleID, tile.trackPiece().trackType().getId());

        tile = world.getTile(new IntPoint2D(15, 10));
        assertEquals(doubleTrackRuleID, tile.trackPiece().trackType().getId());

        tile = world.getTile(new IntPoint2D(17, 10));
        assertEquals(doubleTrackRuleID, tile.trackPiece().trackType().getId());

        tile = world.getTile(new IntPoint2D(20, 10));
        assertEquals(doubleTrackRuleID, tile.trackPiece().trackType().getId());
    }

    /** Tests that the preview of an upgrade shows every tile that building upgrades. */
    @Test
    public void testUpgradePreviewMatchesWhatIsBuilt() {
        testBuildTrack();
        settings.setTrackStrategy(
                BuildTrackStrategy.getSingleRuleInstance(doubleTrackRuleID, gameSession.getWorld()));
        settings.setMode(BuildMode.UPGRADE_TRACK);
        cursor = new IntPoint2D(15, 10);

        trackPlanner.setProposedTrack(cursor, new IntPoint2D(20, 10));
        completeSearch();

        Map<IntPoint2D, TrackPiece> proposed = trackPlanner.proposedTrack();
        for (int x = 15; x <= 20; x++) {
            TrackPiece piece = proposed.get(new IntPoint2D(x, 10));
            assertNotNull(piece, "No preview at x=" + x);
            assertEquals(doubleTrackRuleID, piece.trackType().getId());
        }
    }

    /**
     * Tests remove track behavior.
     */
    @Test
    public void testRemoveTrack() {
        // Build the track.
        testBuildTrack();

        // Then remove some of it.
        settings.setMode(BuildMode.REMOVE_TRACK);
        cursor = new IntPoint2D(15, 10);

        IntPoint2D to = new IntPoint2D(20, 10);
        trackPlanner.setProposedTrack(cursor, to);

        completeSearch();
        assertTrue(trackPlanner.isBuildTrackSuccessful());

        trackPlanner.buildPlanned(cursor, trackBuilder);
        assertEquals(TrackChange.REMOVED, trackChanges.getLast());
    }

    /**
     * Tests that a preview leaves the live world untouched and that each step
     * builds on the pieces proposed by the steps before it.
     */
    @Test
    public void testPreviewBuildsOnEarlierStepsWithoutChangingTheWorld() {
        cursor = new IntPoint2D(10, 10);
        trackPlanner.setProposedTrack(cursor, new IntPoint2D(20, 10));
        completeSearch();
        assertTrue(trackPlanner.isBuildTrackSuccessful());

        Map<IntPoint2D, TrackPiece> proposed = trackPlanner.proposedTrack();
        for (int x = 10; x <= 20; x++) {
            IntPoint2D location = new IntPoint2D(x, 10);
            assertFalse(world.getTile(location).hasTrack());
            assertTrue(proposed.containsKey(location));
        }
        // A middle tile carries the connections of both sections it belongs to.
        TrackPiece middle = proposed.get(new IntPoint2D(15, 10));
        assertTrue(middle.trackConfiguration().contains(TileTransition.EAST));
        assertTrue(middle.trackConfiguration().contains(TileTransition.WEST));
    }

    /**
     * Tests that a preview of track that does not connect to the player's track is
     * refused when new track must stay connected.
     */
    @Test
    public void testDisconnectedPreviewIsRefused() {
        world = MapFixtureFactory2.getCopy(new Rules(false, true));
        Player player = world.getPlayer(0);
        gameSession = TestGameSessions.create(world, player);
        settings = BuildSettings.forWorld(world);
        trackPlanner = new TrackPlanner(world, gameSession, settings, message -> cursorMessage = message, trackChanges::add);
        trackBuilder = new TrackBuilder(new SimpleMoveExecutor(world, player), settings);
        assertTrue(trackBuilder.buildTrack(new IntPoint2D(10, 10), TileTransition.EAST).isSuccess());

        cursor = new IntPoint2D(30, 30);
        trackPlanner.setProposedTrack(cursor, new IntPoint2D(33, 30));
        // The refused step abandons the search, which must then be over.
        completeSearch();

        assertFalse(trackPlanner.isBuildTrackSuccessful());
        assertEquals("Must connect to existing track", cursorMessage);
    }

    /**
     * Tests that the search is over when no path exists or no search was started.
     */
    @Test
    public void testSearchEndsWithoutAPath() {
        completeSearch();

        // There is no track to follow, so a removal preview finds no path.
        settings.setMode(BuildMode.REMOVE_TRACK);
        cursor = new IntPoint2D(10, 10);
        trackPlanner.setProposedTrack(cursor, new IntPoint2D(20, 10));
        completeSearch();

        assertFalse(trackPlanner.isBuildTrackSuccessful());
    }

    /**
     * Tests that a removal preview across a station proposes the removal of both
     * tiles of each section, and leaves the station in the live world.
     */
    @Test
    public void testRemovalPreviewAcrossAStation() {
        testBuildTrack();
        StationBuilder stationBuilder = new StationBuilder(new SimpleMoveExecutor(world, world.getPlayer(0)),
                BuildSettings.forWorld(world), message -> { });
        stationBuilder.chooseStationType(TestConstruction.trackTypeId(world, "station"));
        IntPoint2D stationLocation = new IntPoint2D(15, 10);
        MoveStatus status = stationBuilder.buildStation(stationLocation);
        assertTrue(status.isSuccess(), status.getMessage());
        int stations = world.getStations(world.getPlayer(0)).size();

        settings.setMode(BuildMode.REMOVE_TRACK);
        cursor = new IntPoint2D(14, 10);
        trackPlanner.setProposedTrack(cursor, new IntPoint2D(16, 10));
        completeSearch();
        assertTrue(trackPlanner.isBuildTrackSuccessful());

        Map<IntPoint2D, TrackPiece> proposed = trackPlanner.proposedTrack();
        assertTrue(proposed.containsKey(stationLocation));
        assertNull(proposed.get(stationLocation));
        assertTrue(proposed.containsKey(new IntPoint2D(16, 10)));
        assertTrue(world.getTile(stationLocation).hasTrack());
        assertEquals(stations, world.getStations(world.getPlayer(0)).size());
    }

    /**
     * Continues the path search the way the client does, by calling update, until
     * it is over.
     */
    private void completeSearch() {
        while (trackPlanner.isSearching()) {
            trackPlanner.update();
        }
    }
}
