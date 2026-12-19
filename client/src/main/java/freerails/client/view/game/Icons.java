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

package freerails.client.view.game;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Creates the icons of the game window. They come from the Material Design Icons of Ikonli;
 * where that has no suitable icon, from our own vector icons in the same style: SVG files with
 * a single path on a 24 × 24 grid.
 */
final class Icons {

    /** The size of the icons of the build tab's buttons. */
    static final int BUTTON_SIZE = 24;

    /** The size of the icons in the status bar. */
    static final int STATUS_BAR_SIZE = 14;

    /** The size of the icons in the headers of the side panel's tabs. */
    static final int TAB_SIZE = 16;

    /** The color of all icons, so that both kinds look alike. */
    private static final Color COLOR = Color.web("#222222");

    /** The classpath folder of our own icons. */
    private static final String ICONS_PATH = "/freerails/client/graphics/icons/";

    /** The size of the grid that our own icons are drawn on, as the Material Design Icons are. */
    private static final double GRID = 24;

    /** The path data of an SVG file's path. */
    private static final Pattern PATH_DATA = Pattern.compile("<path\\s[^>]*?\\bd=\"([^\"]+)\"");

    private Icons() {
    }

    /**
     * Creates an icon of the Material Design Icons.
     *
     * @param ikon the icon, such as {@code MaterialDesignP.PAUSE}
     * @param size the size in pixels
     * @return the icon
     */
    static FontIcon icon(Ikon ikon, int size) {
        FontIcon icon = FontIcon.of(ikon, size);
        icon.setIconColor(COLOR);
        return icon;
    }

    /**
     * Creates one of our own icons.
     *
     * @param name the name of its SVG file without the extension, such as {@code build_track}
     * @param size the size in pixels
     * @return the icon, a square of the size, with the margins as drawn
     * @throws IllegalArgumentException if the file does not exist or has not exactly one path
     */
    static Node drawn(String name, int size) {
        SVGPath path = new SVGPath();
        path.setContent(pathData(name));
        path.setFill(COLOR);
        // The empty square keeps the margins of the grid in the size of the icon.
        Rectangle grid = new Rectangle(GRID, GRID, Color.TRANSPARENT);
        Scale scale = new Scale(size / GRID, size / GRID, 0, 0);
        grid.getTransforms().add(scale);
        path.getTransforms().add(scale);
        return new Group(grid, path);
    }

    /**
     * Reads the path data of one of our own icons.
     *
     * @param name the name of its SVG file without the extension
     * @return the path data
     * @throws IllegalArgumentException if the file does not exist or has not exactly one path
     */
    static String pathData(String name) {
        String resource = ICONS_PATH + name + ".svg";
        String svg;
        try (InputStream in = Icons.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalArgumentException("Missing icon: " + resource);
            }
            svg = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the icon " + resource, e);
        }
        Matcher matcher = PATH_DATA.matcher(svg);
        if (!matcher.find()) {
            throw new IllegalArgumentException("The icon " + resource + " has no path.");
        }
        String data = matcher.group(1);
        if (matcher.find() || svg.split("<path\\b", -1).length != 2) {
            throw new IllegalArgumentException("The icon " + resource + " must have exactly one path.");
        }
        return data;
    }
}
