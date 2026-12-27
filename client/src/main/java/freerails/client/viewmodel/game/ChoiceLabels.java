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

import freerails.client.format.MoneyFormatter;
import freerails.client.i18n.Messages;
import freerails.client.i18n.ScenarioNames;
import freerails.client.service.game.CargoChoice;
import freerails.client.service.game.EngineChoice;
import freerails.client.service.game.IndustryChoice;
import freerails.client.service.game.ShopChoice;
import freerails.client.service.game.StationChoice;
import freerails.client.service.game.TrackChoice;
import freerails.util.geometry.IntPoint2D;

/**
 * The texts under which the player chooses things in the dialogs.
 */
public final class ChoiceLabels {

    /** Prevents construction of this utility class. */
    private ChoiceLabels() {
    }

    /**
     * Returns the text of an engine shop.
     *
     * @param shop the shop
     * @return the text
     */
    public static String of(ShopChoice shop) {
        return Messages.text("choice.engine_shop", shop.id(), tile(shop.location()));
    }

    /**
     * Returns the text of an engine type.
     *
     * @param engine the engine
     * @return the text
     */
    public static String of(EngineChoice engine) {
        return ScenarioNames.engine(engine.name()) + " (" + MoneyFormatter.format(engine.price()) + ")";
    }

    /**
     * Returns the text of a wagon type.
     *
     * @param cargo the cargo
     * @return the text
     */
    public static String of(CargoChoice cargo) {
        return ScenarioNames.cargo(cargo.name());
    }

    /**
     * Returns the text of a type of track, bridge, tunnel, or station.
     *
     * @param type the type
     * @return the text
     */
    public static String of(TrackChoice type) {
        return ScenarioNames.track(type.name());
    }

    /**
     * Returns the text of a station.
     *
     * @param station the station
     * @return the text
     */
    public static String of(StationChoice station) {
        return station.name() + " " + tile(station.location());
    }

    /**
     * Returns the text of an industry to build.
     *
     * @param industry the industry
     * @return the text
     */
    public static String of(IndustryChoice industry) {
        return Messages.text("choice.industry", ScenarioNames.terrain(industry.name()),
                MoneyFormatter.format(industry.cost()));
    }

    /**
     * Returns the text of a tile.
     *
     * @param location the tile
     * @return the coordinates in brackets
     */
    private static String tile(IntPoint2D location) {
        return "(" + location.x() + ", " + location.y() + ")";
    }
}
