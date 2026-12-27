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

package freerails.client.i18n;

import java.util.Locale;

/**
 * The names of cargo, terrain, engine, track, and station types for display. The scenario defines
 * these names in English, and the game uses them to find images and colors, so they are translated
 * only when they are shown. A name that the texts do not have, such as that of a new scenario, is
 * shown as the scenario has it.
 */
public final class ScenarioNames {

    /** Prevents construction of this utility class. */
    private ScenarioNames() {
    }

    /**
     * Returns the name of a cargo type.
     *
     * @param name the name in the scenario, for example "Mfg. Goods"
     * @return the name for display
     */
    public static String cargo(String name) {
        return Messages.textOr("name.cargo." + keyOf(name), name);
    }

    /**
     * Returns the name of a terrain type, also of an industry.
     *
     * @param name the name in the scenario, for example "Sugar_Plant."
     * @return the name for display; an unknown name has spaces and no period at its end
     */
    public static String terrain(String name) {
        String readable = name.replace('_', ' ');
        return Messages.textOr("name.terrain." + keyOf(name),
                readable.endsWith(".") ? readable.substring(0, readable.length() - 1) : readable);
    }

    /**
     * Returns the name of an engine type.
     *
     * @param name the name in the scenario
     * @return the name for display
     */
    public static String engine(String name) {
        return Messages.textOr("name.engine." + keyOf(name), name);
    }

    /**
     * Returns the name of a track type, also of a bridge, a tunnel, or the track of a station.
     *
     * @param name the name in the scenario, for example "double track"
     * @return the name for display
     */
    public static String track(String name) {
        return Messages.textOr("name.track." + keyOf(name), name);
    }

    /**
     * Returns the name of a station type, which starts a text or stands alone.
     *
     * @param name the capitalized name of the station's track type, for example "Depot"
     * @return the name for display
     */
    public static String station(String name) {
        return Messages.textOr("name.station." + keyOf(name), name);
    }

    /**
     * Returns the last part of the key of a name.
     *
     * @param name the name in the scenario, for example "Mfg. Goods"
     * @return the part, for example "mfg_goods"
     */
    static String keyOf(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }
}
