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
import com.google.gson.JsonParseException;
import freerails.util.json.JsonFiles;
import freerails.util.text.BinaryNumberFormatter;

import java.awt.Image;
import java.awt.Rectangle;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * The track graphics: one sheet of tiles for each track type, and an index that says which track
 * configuration is in which cell. The Gradle task {@code generateTrackTiles} draws the sheets and
 * writes the index.
 *
 * @param columns the number of tiles in a row of every sheet
 * @param tiles the names of the configurations (see {@link #configurationName}) in the cells of each
 *              sheet, row by row, keyed by the name of the track type; an empty name is an empty cell
 */
public record TrackTiles(int columns, Map<String, List<String>> tiles) {

    /** The index, relative to the graphics folder. */
    public static final String INDEX_FILE = "track/tiles.json";

    private static final Gson GSON = new Gson();

    /**
     * Loads the index of the game's track graphics.
     *
     * @return the index
     * @throws IOException if the index is missing or invalid
     */
    public static TrackTiles load() throws IOException {
        String resource = ImageLoader.GRAPHICS_PATH + INDEX_FILE;
        try (InputStream in = TrackTiles.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Couldn't find: " + resource);
            }
            return load(in);
        }
    }

    /**
     * Loads an index from a stream, which is not closed.
     *
     * @param in source of the JSON object
     * @return the index
     * @throws IOException if the stream cannot be read or holds no valid index
     */
    static TrackTiles load(InputStream in) throws IOException {
        TrackTiles index;
        try {
            index = JsonFiles.load(GSON, in, TrackTiles.class);
        } catch (JsonParseException e) {
            throw new IOException("Invalid index of the track tiles.", e);
        }
        if (index == null || index.columns <= 0 || index.tiles == null) {
            throw new IOException("Incomplete index of the track tiles.");
        }
        return index;
    }

    /**
     * Returns the name of a track configuration in the index: its 8 directions, clockwise from
     * north, each 1 if there is track.
     *
     * @param configuration the 8-bit configuration, with north as the lowest bit
     * @return the name, such as {@code 10001000} for a straight from north to south
     */
    public static String configurationName(int configuration) {
        return BinaryNumberFormatter.formatWithLowBitOnLeft(configuration, 8);
    }

    /**
     * Returns the file of the sheet of a track type, relative to the graphics folder.
     *
     * @param trackType the name of the track type
     * @return the file name
     */
    public static String sheetFile(String trackType) {
        return "track/" + trackType.replace(' ', '_') + ".png";
    }

    /**
     * Cuts a tile out of its sheet.
     *
     * @param imageLoader loads the sheet
     * @param trackType the name of the track type
     * @param configuration the 8-bit track configuration
     * @param size the edge length the tile is scaled to
     * @return the tile
     * @throws IOException if the track type has no such tile or the sheet cannot be loaded
     */
    public Image getTile(ImageLoader imageLoader, String trackType, int configuration, int size) throws IOException {
        String name = configurationName(configuration);
        int cell = tiles.getOrDefault(trackType, List.of()).indexOf(name);
        if (cell < 0) {
            throw new IOException("No tile " + name + " of the track type \"" + trackType + "\" in " + INDEX_FILE
                    + ". Run the Gradle task generateTrackTiles.");
        }
        String sheet = sheetFile(trackType);
        int tileSize = imageLoader.getImage(sheet).getWidth(null) / columns;
        Rectangle region = new Rectangle(cell % columns * tileSize, cell / columns * tileSize, tileSize, tileSize);
        return imageLoader.getScaledRegion(sheet, region, size);
    }
}
