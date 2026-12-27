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

import freerails.client.i18n.Messages;
import freerails.client.i18n.ScenarioNames;
import freerails.util.geometry.IntPoint2D;
import freerails.client.service.game.TileInfo;
import freerails.client.format.MoneyFormatter;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The text of the terrain tab, describing the tile under the map cursor.
 * Confined to the user interface thread.
 */
public final class TileInfoViewModel {

    private final ReadOnlyStringWrapper terrainText = new ReadOnlyStringWrapper(this, "terrainText",
            Messages.text("terrain.no_tile"));

    /** Creates the text for no tile. */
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
     * Shows a tile.
     *
     * @param info the tile, or empty if the cursor is not on the map
     */
    public void show(Optional<TileInfo> info) {
        if (info.isEmpty()) {
            terrainText.set(Messages.text("terrain.no_tile"));
            return;
        }
        TileInfo tile = info.get();
        IntPoint2D position = tile.position();
        List<String> lines = new ArrayList<>();
        lines.add(Messages.text("terrain.title", ScenarioNames.terrain(tile.terrainName()), position));
        lines.add(Messages.text("terrain.track_cost", MoneyFormatter.format(tile.trackCostPerMile())));
        if (tile.industryCost() != null) {
            lines.add(Messages.text("terrain.industry_cost", MoneyFormatter.format(tile.industryCost())));
        }
        tile.supplies().forEach(supply -> lines.add(Messages.text("terrain.supplies",
                ScenarioNames.cargo(supply.cargo()), supply.carLoadsPerYear())));
        tile.demands().forEach(demand -> lines.add(Messages.text("terrain.demands",
                ScenarioNames.cargo(demand.cargo()), demand.tilesNeeded())));
        tile.conversions().forEach(conversion -> lines.add(Messages.text("terrain.converts",
                ScenarioNames.cargo(conversion.from()), ScenarioNames.cargo(conversion.to()))));
        terrainText.set(String.join("\n", lines) + "\n");
    }
}
