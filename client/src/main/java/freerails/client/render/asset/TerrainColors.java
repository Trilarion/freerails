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

package freerails.client.render.asset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import freerails.util.color.ARGBColor;
import freerails.util.json.ARGBColorAdapter;
import freerails.util.json.JsonFiles;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.util.Map;

/**
 * Reads the overview map colors of the terrain types, a client resource keyed by terrain name.
 */
public final class TerrainColors {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(ARGBColor.class, new ARGBColorAdapter())
            .create();
    private static final Type COLORS_BY_NAME = new TypeToken<Map<String, ARGBColor>>() {}.getType();

    /**
     * Prevents instantiation of this utility class.
     */
    private TerrainColors() {}

    /**
     * Loads terrain colors keyed by terrain name from a stream, so that it also works for
     * resources inside a JAR. The stream is not closed.
     *
     * @param in source of the JSON object
     * @return map of terrain names to colors
     * @throws IOException if the stream cannot be read or holds no JSON object
     */
    public static Map<String, ARGBColor> load(InputStream in) throws IOException {
        Map<String, ARGBColor> colors;
        try {
            colors = JsonFiles.load(GSON, in, COLORS_BY_NAME);
        } catch (JsonParseException e) {
            throw new IOException("Invalid terrain colors.", e);
        }
        if (colors == null) {
            throw new IOException("Terrain colors are empty.");
        }
        return colors;
    }
}
