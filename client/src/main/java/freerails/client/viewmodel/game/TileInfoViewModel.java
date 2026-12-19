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

import freerails.model.operations.StationCargoSummary;
import freerails.util.geometry.IntPoint2D;
import freerails.client.service.game.TileInfo;
import freerails.client.format.MoneyFormatter;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;

import java.util.Optional;

/**
 * The texts of the terrain and station tabs, describing the tile under the map cursor.
 * Confined to the user interface thread.
 */
public final class TileInfoViewModel {

    /** The terrain text without a tile. */
    static final String NO_TERRAIN = "Move the map cursor over a tile to see terrain details.";
    /** The station text without a tile. */
    static final String NO_STATION = "Move the map cursor over a station to see its cargo details.";

    private final ReadOnlyStringWrapper terrainText = new ReadOnlyStringWrapper(this, "terrainText", NO_TERRAIN);
    private final ReadOnlyStringWrapper stationText = new ReadOnlyStringWrapper(this, "stationText", NO_STATION);

    /** Creates the texts for no tile. */
    public TileInfoViewModel() {}

    /**
     * Returns the description of the tile's terrain.
     *
     * @return the property
     */
    public ReadOnlyStringProperty terrainTextProperty() {
        return terrainText.getReadOnlyProperty();
    }

    /**
     * Returns the description of the player's station on the tile.
     *
     * @return the property
     */
    public ReadOnlyStringProperty stationTextProperty() {
        return stationText.getReadOnlyProperty();
    }

    /**
     * Shows a tile.
     *
     * @param info the tile, or empty if the cursor is not on the map
     */
    public void show(Optional<TileInfo> info) {
        if (info.isEmpty()) {
            terrainText.set(NO_TERRAIN);
            stationText.set(NO_STATION);
            return;
        }
        TileInfo tile = info.get();
        IntPoint2D position = tile.position();
        StringBuilder terrain = new StringBuilder()
                .append(tile.terrainName()).append(" at ").append(position).append('\n')
                .append("Right-of-way for track: ").append(MoneyFormatter.format(tile.trackCostPerMile())).append(" per mile.\n");
        if (tile.industryCost() != null) {
            terrain.append("Industry construction: ").append(MoneyFormatter.format(tile.industryCost())).append('\n');
        }
        tile.supplies().forEach(supply -> terrain.append("Supplies ").append(supply.cargo())
                .append(": ").append(supply.carLoadsPerYear()).append(" cars/year\n"));
        tile.demands().forEach(demand -> terrain.append("Demands ").append(demand.cargo())
                .append(" (").append(demand.tilesNeeded())
                .append(demand.tilesNeeded() == 1 ? " tile" : " tiles").append(" needed)\n"));
        tile.conversions().forEach(conversion -> terrain.append("Converts ").append(conversion.from())
                .append(" to ").append(conversion.to()).append('\n'));
        terrainText.set(terrain.toString());

        if (tile.station().isEmpty()) {
            stationText.set("No station at " + position + '.');
            return;
        }
        TileInfo.StationInfo station = tile.station().get();
        StringBuilder text = new StringBuilder().append(station.name()).append(" at ").append(position).append('\n');
        for (StationCargoSummary.CargoLine line : station.cargos()) {
            text.append(line.cargo().getName())
                    .append(" — demand: ").append(line.demanded() ? "yes" : "no")
                    .append(", supply: ").append(line.supplyCarLoadsPerYear())
                    .append(" cars/year, waiting: ").append(line.waitingCarLoads())
                    .append(" loads\n");
        }
        stationText.set(text.toString());
    }
}
