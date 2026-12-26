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

package freerails.client.render.terrain;

/**
 * The colors of a look and the strength of its effects.
 *
 * @param vintage whether things are drawn with ink lines, like an old map, instead of light and shadow
 * @param grass the color of clear land
 * @param dryGrass the second color of clear land, in large patches
 * @param jungle the color of the ground of the jungle
 * @param desert the color of the desert
 * @param hills the color of hills
 * @param foothills the color of foothills
 * @param mountains the color of mountains
 * @param snow the color of the highest summits
 * @param deepSea the color of the sea far from the coast
 * @param shallowSea the color of the sea at the coast
 * @param river the color of rivers
 * @param bank the color of river banks
 * @param street the color of the ground of cities
 * @param relief how strongly slopes are shaded
 * @param grain how strongly single pixels differ
 * @param roofs the colors of roofs
 * @param fields the colors of fields
 */
record Palette(boolean vintage, int grass, int dryGrass, int jungle, int desert, int hills, int foothills,
               int mountains, int snow, int deepSea, int shallowSea, int river, int bank, int street,
               double relief, double grain, int[] roofs, int[] fields) {

    /** The color of ink lines. */
    static final int INK = 0x3a2c20;

    static final Palette NATURAL = new Palette(false, 0xa0bc7d, 0x90b070, 0x649053, 0xddca96, 0xa6af73, 0xac976d,
            0x959296, 0xf6f6f5, 0x3f76a2, 0x7db9c7, 0x4785af, 0xadb382, 0xbfb8ac, 1.15, 0.04,
            new int[]{0xac614d, 0xbb7656, 0x965a4f, 0x99938b, 0xc4b49f, 0x7c7674},
            new int[]{0xd3c475, 0xafbd6b, 0xc3ae6d, 0x96af64, 0xdacf91});

    static final Palette VINTAGE = new Palette(true, 0xeee2c4, 0xe8dab8, 0xcfd3a6, 0xf0dcae, 0xe6dcb0, 0xe3c79a,
            0xcdbba6, 0xf6efdf, 0xbccfc8, 0xd3ddd0, 0x9dbcbc, 0xe0d4b2, 0xe6cfb4, 0.3, 0.03,
            new int[]{0xb8574a, 0xb8574a, 0xa94c42, 0xc4705c},
            new int[]{0xe9dca0, 0xdedaa0, 0xe8d294, 0xd5d69c});

    /**
     * Returns the color of a roof.
     *
     * @param number any number that is not negative
     * @return the color
     */
    int roof(int number) {
        return roofs[number % roofs.length];
    }

    /**
     * Returns the color of a tile until its picture is ready.
     *
     * @param kind the kind of the tile
     * @return the color
     */
    int plain(TerrainKind kind) {
        return vintage ? Colors.mix(kind.plainColor(), kind.isSea() ? shallowSea : grass, 0.7) : kind.plainColor();
    }
}
