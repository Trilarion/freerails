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

package freerails.client.viewmodel.game;

import freerails.client.service.game.StationChoice;
import freerails.client.service.game.StationMap;
import freerails.client.viewmodel.TestGame;
import freerails.client.viewmodel.game.SelectStationViewModel.Edit;
import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoCategory;
import freerails.model.map.TileTransition;
import freerails.model.operations.StationCargoSummary.CargoLine;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the choice of a station on the simplified map. */
public class SelectStationViewModelTest {

    private static final IntPoint2D WEST = new IntPoint2D(10, 20);
    private static final IntPoint2D MIDDLE = new IntPoint2D(20, 20);
    private static final IntPoint2D EAST = new IntPoint2D(40, 20);
    private static final IntPoint2D NORTH = new IntPoint2D(20, 5);

    private final List<StationChoice> accepted = new ArrayList<>();

    /**
     * Creates a station.
     *
     * @param id the id
     * @param location the tile
     * @param cargos the cargo lines
     * @return the station
     */
    private static StationMap.Station station(int id, IntPoint2D location, CargoLine... cargos) {
        return new StationMap.Station(new StationChoice(id, "Station " + id, location), List.of(cargos));
    }

    /**
     * Creates a choice among the stations 0 (west), 1 (middle), 2 (east), and 3 (north).
     *
     * @param stops the stations of the schedule
     * @param index the edited stop
     * @param edit what the station is for
     * @return the choice
     */
    private SelectStationViewModel choice(List<Integer> stops, int index, Edit edit) {
        return new SelectStationViewModel(new StationMap(List.of(station(0, WEST), station(1, MIDDLE), station(2, EAST),
                station(3, NORTH)), List.of()), stops, index, edit, accepted::add);
    }

    /**
     * Returns the id of the selected station.
     *
     * @param choice the choice
     * @return the id
     */
    private static int selected(SelectStationViewModel choice) {
        return choice.selectedProperty().get().choice().id();
    }

    /** Tests that a changed stop moves with the selection, and its number and the route with it. */
    @Test
    public void testChange() {
        SelectStationViewModel choice = choice(List.of(0, 1, 0, 2), 1, Edit.CHANGE);
        assertEquals("Stop 2", choice.title());
        assertEquals(1, selected(choice));
        assertEquals(Map.of(0, "1, 3", 1, "2", 2, "4"), choice.stopNumbers());
        assertEquals(List.of(new StationMap.Line(WEST, MIDDLE),
                new StationMap.Line(WEST, EAST)), choice.route(), "The way back is the same line.");

        choice.move(TileTransition.EAST);
        assertEquals(Map.of(0, "1, 3", 2, "2, 4"), choice.stopNumbers());
        assertEquals(List.of(new StationMap.Line(WEST, EAST)), choice.route());

        assertTrue(accepted.isEmpty());
        choice.accept();
        assertEquals(List.of(new StationChoice(2, "Station 2", EAST)), accepted);
    }

    /** Tests a new stop at the end and an urgent one before the next stop. */
    @Test
    public void testNewStops() {
        SelectStationViewModel added = choice(List.of(0, 1), 2, Edit.ADD);
        assertEquals("Stop 3 (new)", added.title());
        assertEquals(Map.of(0, "1", 1, "2", 2, "3"), added.stopNumbers());
        assertEquals(3, added.route().size());

        SelectStationViewModel urgent = choice(List.of(0, 1), 1, Edit.URGENT);
        assertEquals("Stop 2 (urgent)", urgent.title());
        assertEquals(Map.of(0, "1", 2, "2", 1, "3"), urgent.stopNumbers());

        SelectStationViewModel first = choice(List.of(), 0, Edit.ADD);
        assertEquals(Map.of(0, "1"), first.stopNumbers());
        assertEquals(List.of(), first.route());

        assertEquals(0, selected(choice(List.of(3, 2, 1, 0), 4, Edit.ADD)), "All stations have a stop already.");
    }

    /** Tests the number pad and arrow keys. */
    @Test
    public void testMove() {
        SelectStationViewModel choice = choice(List.of(0), 0, Edit.CHANGE);
        choice.move(TileTransition.WEST);
        assertEquals(0, selected(choice), "There is no station further west.");
        choice.move(TileTransition.EAST);
        assertEquals(1, selected(choice), "The nearest one comes first.");
        choice.move(TileTransition.NORTH);
        assertEquals(3, selected(choice));
        choice.move(TileTransition.SOUTH_EAST);
        assertEquals(2, selected(choice));
        choice.move(TileTransition.NORTH_WEST);
        assertEquals(3, selected(choice));
        choice.move(TileTransition.SOUTH);
        assertEquals(1, selected(choice));
    }

    /** Tests that the mouse selects the nearest station and that all stations are inside the map. */
    @Test
    public void testSelectNearest() {
        SelectStationViewModel choice = choice(List.of(0), 0, Edit.CHANGE);
        for (StationMap.Station station : choice.map().stations()) {
            StationMapGeometry.Position position = choice.geometry().position(station.choice().location());
            assertTrue(position.x() >= StationMapGeometry.MARGIN - 0.01
                    && position.x() <= SelectStationViewModel.MAP_WIDTH - StationMapGeometry.MARGIN + 0.01);
            assertTrue(position.y() >= StationMapGeometry.MARGIN - 0.01
                    && position.y() <= SelectStationViewModel.MAP_HEIGHT - StationMapGeometry.MARGIN + 0.01);
            choice.selectNearest(position.x() + 5, position.y() - 5);
            assertEquals(station, choice.selectedProperty().get());
        }
    }

    /** Tests that a single station is in the center, at the largest scale. */
    @Test
    public void testSingleStation() {
        SelectStationViewModel choice = new SelectStationViewModel(
                new StationMap(List.of(station(7, WEST)), List.of()), List.of(), 0, Edit.ADD, accepted::add);
        assertEquals(StationMapGeometry.MAXIMUM_SCALE, choice.geometry().scale());
        assertEquals(new StationMapGeometry.Position(SelectStationViewModel.MAP_WIDTH / 2,
                SelectStationViewModel.MAP_HEIGHT / 2), choice.geometry().position(WEST));
    }

    /** Tests the texts beside the map. */
    @Test
    public void testTexts() {
        Cargo mail = new Cargo(0, "Mail", CargoCategory.MAIL, 1);
        Cargo coal = new Cargo(1, "Coal", CargoCategory.BULK_FREIGHT, 1);
        Cargo steel = new Cargo(2, "Steel", CargoCategory.BULK_FREIGHT, 1);
        SelectStationViewModel choice = new SelectStationViewModel(new StationMap(List.of(
                station(0, WEST, new CargoLine(mail, true, 0, 85), new CargoLine(coal, false, 80, 39),
                        new CargoLine(steel, true, 0, 0)),
                station(1, EAST)), List.of()), List.of(0), 0, Edit.CHANGE, accepted::add);
        assertEquals("Mail: 2\nCoal: less than 1", choice.waitingText());
        assertEquals("Mail\nSteel", choice.demandText());

        choice.move(TileTransition.EAST);
        assertEquals("nothing", choice.waitingText());
        assertEquals("nothing", choice.demandText());
    }

    /** Tests that the map has the player's stations and each piece of track once. */
    @Test
    public void testStationMap() {
        TestGame game = new TestGame();
        StationMap map = game.queries.stationMap().join();
        assertEquals(List.of(new IntPoint2D(10, 10), new IntPoint2D(20, 10), new IntPoint2D(30, 10)),
                map.stations().stream().map(station -> station.choice().location()).toList());
        assertEquals(20, map.track().size());
        assertTrue(map.track().contains(new StationMap.Line(new IntPoint2D(10, 10), new IntPoint2D(11, 10))));
    }
}
