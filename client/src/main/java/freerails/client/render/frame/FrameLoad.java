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

package freerails.client.render.frame;

import freerails.util.concurrent.TimingWindow.Summary;

/**
 * How long the frames of the last seconds took to render, in milliseconds.
 *
 * @param withBackground the frames for which the background was drawn again
 * @param withoutBackground the other frames
 */
public record FrameLoad(Summary withBackground, Summary withoutBackground) {

    /** The load without any frame. */
    public static final FrameLoad NONE = new FrameLoad(Summary.NONE, Summary.NONE);

    /**
     * Returns the times of all frames.
     *
     * @return the summary
     */
    public Summary all() {
        return withBackground.plus(withoutBackground);
    }
}
