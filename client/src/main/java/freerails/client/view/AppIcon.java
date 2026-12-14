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

package freerails.client.view;

import freerails.client.render.asset.DockIcon;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * The icon of the application, which every window shows in its title bar and the task bar. A dialog
 * takes the icon of its owner, but another window does not. The images are drawn by the Gradle task
 * {@code generateAppIcon}.
 */
public final class AppIcon {

    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};
    private static final int DOCK_SIZE = 256;

    private static List<Image> images;

    private AppIcon() {}

    /**
     * Gives a window the icon, on the JavaFX application thread.
     *
     * @param stage the window
     */
    public static void addTo(Stage stage) {
        if (images == null) {
            images = Arrays.stream(SIZES).mapToObj(size -> new Image(url(size).toExternalForm())).toList();
        }
        stage.getIcons().setAll(images);
    }

    /** Gives the application the icon in the Dock of macOS, which does not use those of the windows. */
    public static void showInDock() {
        DockIcon.set(url(DOCK_SIZE));
    }

    /**
     * Returns the location of the icon in a size.
     *
     * @param size the edge length in pixels
     * @return the location
     * @throws NullPointerException if there is no icon of this size
     */
    private static URL url(int size) {
        String resource = "/freerails/client/graphics/app_icon/app_icon_" + size + ".png";
        return Objects.requireNonNull(AppIcon.class.getResource(resource), "Missing application icon: " + resource);
    }
}
