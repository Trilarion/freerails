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

package freerails.client.session;

import freerails.move.map.MapUpdateMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.WorldMapListener;

import freerails.util.geometry.IntRectangle;
import freerails.move.game.AdvanceClockMove;
import freerails.move.ContainerMove;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import java.util.Objects;
import java.util.ArrayList;
import java.util.Collection;

/**
 * A central point at which a client may register to receive moves which have
 * been committed.
 */
public class MoveDispatcher implements MoveReceiver {

    private final Collection<MoveReceiver> moveReceivers = new ArrayList<>();
    private final Collection<MoveReceiver> splitMoveReceivers = new ArrayList<>();
    private final Collection<WorldMapListener> mapListeners = new ArrayList<>();
    private long lastTickTime = System.currentTimeMillis();

    /**
     * Returns the last tick time.
     *
     * @return the last tick time produced by this method
     */
    public long getLastTickTime() {
        return lastTickTime;
    }

    /**
     * Adds the complete move receiver.
     *
     * @param moveReceiver the move receiver parameter
     */
    public void addCompleteMoveReceiver(MoveReceiver moveReceiver) {
        moveReceivers.add(Objects.requireNonNull(moveReceiver));
    }

    /**
     * Removes a complete move receiver.
     *
     * @param moveReceiver the receiver to remove
     */
    public void removeCompleteMoveReceiver(MoveReceiver moveReceiver) {
        moveReceivers.remove(moveReceiver);
    }

    /**
     * Adds the split move receiver.
     *
     * @param moveReceiver the move receiver parameter
     */
    public void addSplitMoveReceiver(MoveReceiver moveReceiver) {
        splitMoveReceivers.add(Objects.requireNonNull(moveReceiver));
    }

    /**
     * Adds the map listener.
     *
     * @param listener the listener parameter
     */
    public void addMapListener(WorldMapListener listener) {
        mapListeners.add(Objects.requireNonNull(listener));
    }

    /**
     * Removes a map listener.
     *
     * @param listener listener to remove
     */
    public void removeMapListener(WorldMapListener listener) {
        mapListeners.remove(listener);
    }

    /**
     * Tells the map listeners that every tile may have changed, because the world was replaced
     * rather than changed by moves.
     *
     * @param mapSize the size of the map in tiles
     */
    public void mapReplaced(IntPoint2D mapSize) {
        IntRectangle wholeMap = new IntRectangle(0, 0, mapSize.x(), mapSize.y());
        for (WorldMapListener listener : mapListeners) {
            listener.tilesChanged(wholeMap);
        }
    }

    /**
     * Performs the process operation.
     *
     * @param move the move parameter
     */
    @Override
    public void process(Move move) {
        // all move receivers process the move
        for (MoveReceiver moveReceiver : moveReceivers) {
            moveReceiver.process(move);
        }

        // split the move and process it
        splitMove(move);
    }

    /**
     * Passes every non-container move inside the supplied move to the split move receivers and
     * map listeners.
     *
     * @param move the move to split
     */
    private void splitMove(Move move) {
        for (Move leaf : ContainerMove.leaves(move)) {

            // all split move receivers process the move
            for (MoveReceiver moveReceiver : splitMoveReceivers) {
                moveReceiver.process(leaf);
            }

            if (leaf instanceof MapUpdateMove mapUpdateMove) {
                IntRectangle rectangle = mapUpdateMove.getUpdatedTiles();
                if (!rectangle.isEmpty()) {
                    for (WorldMapListener listener : mapListeners) {
                        listener.tilesChanged(rectangle);
                    }
                }
            } else if (leaf instanceof AdvanceClockMove) {
                lastTickTime = System.currentTimeMillis();
            }
        }
    }

}