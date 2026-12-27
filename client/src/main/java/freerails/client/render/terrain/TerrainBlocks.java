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

import freerails.client.render.asset.ZoomLevel;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntRectangle;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The terrain of the detailed map, divided into square blocks that other threads draw in the
 * background. {@link #show} says which part of the map is needed, {@link #collectFinished} takes
 * over what has been drawn since, and {@link #paint} paints what is there: a block, or for a
 * missing one the enlarged picture of the farthest zoom level, or else plain colors.
 * <p>
 * The whole map is drawn at the farthest zoom level and kept. Of the closer levels only the blocks
 * used last are kept. A block whose tiles changed is shown until it has been drawn again.
 * <p>
 * All methods must be called on the thread that may read the world. The drawing threads only get
 * unchangeable copies of the tiles.
 */
public final class TerrainBlocks implements AutoCloseable {

    /** How many tiles away a changed terrain can be seen. */
    static final int TERRAIN_REACH = 4;
    /** How many tiles away changed track can be seen, because no trees stand beside it. */
    static final int TRACK_REACH = 2;
    /** The blocks of the closer zoom levels that are kept, each of about 0.6 MB, if fewer are needed. */
    private static final int KEPT_BLOCKS = 170;
    /** The blocks near built track of which the ground is kept, to draw them again quickly. */
    private static final int KEPT_GROUNDS = 32;
    private static final int MOST_THREADS = 4;
    private static final TaggedLogger LOGGER = Logger.tag("TerrainBlocks");

    private final TerrainMap map;
    private final Executor threads;
    private final int mostInWork;
    private final int keptBlocks;
    private final Queue<Result> results = new ConcurrentLinkedQueue<>();
    private final Map<Position, Block> blocks = new HashMap<>();
    /** The blocks to draw, the most urgent first: the visible ones, the whole map, and the margin. */
    private List<Position> visibleBlocks = List.of();
    private final List<Position> mapBlocks;
    private List<Position> marginBlocks = List.of();
    private Rectangle shownVisible;
    private Rectangle shownArea;
    private ZoomLevel shownZoom = ZoomLevel.CLOSE;
    private Look look;
    /** Whether the look changed since the last call of {@link #collectFinished()}. */
    private boolean styleChanged;
    private int inWork;
    /** Counts the calls that change what is shown, to find the blocks not used for the longest time. */
    private long useCount;
    private boolean closed;

    /**
     * The place of a block.
     *
     * @param zoom the zoom level
     * @param column the number of blocks to its left
     * @param row the number of blocks above it
     */
    private record Position(ZoomLevel zoom, int column, int row) {

        /**
         * Returns the pixels of the map the block covers.
         *
         * @return the area
         */
        Rectangle area() {
            return new Rectangle(column * BlockFrame.SIZE, row * BlockFrame.SIZE, BlockFrame.SIZE, BlockFrame.SIZE);
        }
    }

    /** What is known of a block. */
    private static final class Block {
        /** The picture, or {@code null} if there is none yet. */
        private BufferedImage image;
        /** The ground, if it is kept. */
        private BlockPainter.GroundImage ground;
        /** Counts the changes of the terrain, and of the terrain and the track. */
        private int terrainChanges;
        private int changes;
        /** The number of changes the picture contains. */
        private int drawnChanges = -1;
        private boolean inWork;
        private long lastUse;
        private long groundUse;

        /**
         * Returns whether the block has to be drawn, for the first time or again.
         *
         * @return whether the picture is missing or old, and nobody is drawing it
         */
        private boolean isWaiting() {
            return !inWork && drawnChanges != changes;
        }
    }

    /**
     * What a drawing thread returns.
     *
     * @param look the look it was drawn in
     * @param position the block
     * @param terrainChanges the changes of the terrain before it was drawn
     * @param changes the changes before it was drawn
     * @param ground the ground, or {@code null} if drawing failed
     * @param image the picture, or {@code null} if drawing failed
     */
    private record Result(Look look, Position position, int terrainChanges, int changes,
                          BlockPainter.GroundImage ground, BufferedImage image) {}

    /** A look with its painters, of which each thread borrows one. */
    private static final class Look {
        private final TerrainStyle style;
        private final PainterResources resources;
        private final Queue<BlockPainter> painters = new ConcurrentLinkedQueue<>();

        /**
         * Creates a look.
         *
         * @param style the style
         */
        private Look(TerrainStyle style) {
            this.style = style;
            resources = new PainterResources(style);
        }

        /**
         * Draws a block. Called on a drawing thread.
         *
         * @param position the block
         * @param terrain its tiles
         * @param terrainChanges the changes of the terrain so far
         * @param changes the changes so far
         * @param ground the ground if it is known, or {@code null}
         * @return the result
         */
        private Result draw(Position position, TerrainSnapshot terrain, int terrainChanges, int changes,
                            BlockPainter.GroundImage ground) {
            BlockPainter painter = painters.poll();
            if (painter == null) {
                painter = new BlockPainter(style, resources);
            }
            int size = BlockFrame.tilesPerBlock(position.zoom());
            int x = position.column() * size;
            int y = position.row() * size;
            BlockPainter.GroundImage base = ground != null ? ground
                    : painter.paintGround(terrain, position.zoom(), x, y);
            BufferedImage image = painter.paintObjects(base, terrain, position.zoom(), x, y);
            painters.add(painter);
            return new Result(this, position, terrainChanges, changes, base, image);
        }
    }

    /**
     * Creates the terrain of a world. Nothing is drawn before {@link #show} is called.
     *
     * @param world the world
     * @param style the look
     * @param threads runs the drawing, see {@link #newThreads()}; may also run it at once
     */
    public TerrainBlocks(UnmodifiableWorld world, TerrainStyle style, Executor threads) {
        this(world, style, threads, KEPT_BLOCKS);
    }

    /**
     * Creates the terrain of a world with another limit.
     *
     * @param world the world
     * @param style the look
     * @param threads runs the drawing
     * @param keptBlocks how many blocks of the closer zoom levels are kept if fewer are needed
     */
    TerrainBlocks(UnmodifiableWorld world, TerrainStyle style, Executor threads, int keptBlocks) {
        this.keptBlocks = keptBlocks;
        map = new TerrainMap(world);
        this.threads = Objects.requireNonNull(threads, "threads");
        look = new Look(style);
        // A few more than there are threads, so that none waits until the next call.
        mostInWork = 2 * threadCount();
        int size = ZoomLevel.FAR.tileSize();
        mapBlocks = positions(new Rectangle(0, 0, map.width() * size, map.height() * size), ZoomLevel.FAR);
    }

    /**
     * Returns the number of threads that draw.
     *
     * @return about half the processors, so that the game keeps running smoothly
     */
    private static int threadCount() {
        return Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, MOST_THREADS);
    }

    /**
     * Creates the threads for drawing. They do not keep the program running.
     * <p>
     * They must not have a low priority: while other programs use all processors, such a thread gets no
     * time, not even to reach a safepoint, and then the whole virtual machine waits for it for seconds.
     *
     * @return the threads, which the caller shuts down
     */
    public static ExecutorService newThreads() {
        AtomicInteger number = new AtomicInteger();
        return Executors.newFixedThreadPool(threadCount(), task -> {
            Thread thread = new Thread(task, "FreeRails terrain " + number.incrementAndGet());
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY);
            return thread;
        });
    }

    /**
     * Sets the look. If it is another one, everything is drawn again.
     *
     * @param style the look
     */
    public void setStyle(TerrainStyle style) {
        if (style != look.style) {
            look = new Look(style);
            styleChanged = true;
            blocks.clear();
            inWork = 0;
            startWork();
        }
    }

    /**
     * Says what is needed next.
     *
     * @param visible the visible pixels of the map
     * @param area the pixels that are painted, a larger part of the map
     * @param zoom the zoom level
     */
    public void show(Rectangle visible, Rectangle area, ZoomLevel zoom) {
        if (zoom == shownZoom && visible.equals(shownVisible) && area.equals(shownArea)) {
            return;
        }
        shownVisible = new Rectangle(visible);
        shownArea = new Rectangle(area);
        shownZoom = zoom;
        visibleBlocks = positions(shownVisible, zoom);
        marginBlocks = positions(shownArea, zoom);
        useCount++;
        for (Position position : marginBlocks) {
            block(position).lastUse = useCount;
        }
        startWork();
    }

    /**
     * Returns the blocks in an area, from its center outwards.
     *
     * @param area the pixels of the map
     * @param zoom the zoom level
     * @return the blocks
     */
    private static List<Position> positions(Rectangle area, ZoomLevel zoom) {
        List<Position> positions = new ArrayList<>();
        if (area.isEmpty()) {
            return positions;
        }
        for (int row = area.y / BlockFrame.SIZE; row <= (area.y + area.height - 1) / BlockFrame.SIZE; row++) {
            for (int column = area.x / BlockFrame.SIZE;
                 column <= (area.x + area.width - 1) / BlockFrame.SIZE; column++) {
                positions.add(new Position(zoom, column, row));
            }
        }
        positions.sort(Comparator.comparingDouble(position -> Math.hypot(
                position.area().getCenterX() - area.getCenterX(), position.area().getCenterY() - area.getCenterY())));
        return positions;
    }

    /**
     * Returns the state of a block.
     *
     * @param position the block
     * @return its state, new if nothing was known
     */
    private Block block(Position position) {
        return blocks.computeIfAbsent(position, key -> new Block());
    }

    /**
     * Looks at tiles that may have changed and has the blocks drawn again that show a change.
     *
     * @param tiles the tiles, all on the map
     */
    public void tilesChanged(IntRectangle tiles) {
        for (int y = tiles.y(); y < tiles.y() + tiles.height(); y++) {
            for (int x = tiles.x(); x < tiles.x() + tiles.width(); x++) {
                switch (map.update(x, y)) {
                    case TERRAIN -> markChanged(x, y, TERRAIN_REACH, true);
                    case TRACK -> markChanged(x, y, TRACK_REACH, false);
                    case NONE -> {
                        // nothing that is drawn here
                    }
                }
            }
        }
        startWork();
    }

    /**
     * Marks the blocks around a tile as changed.
     *
     * @param x the column of the tile
     * @param y the row of the tile
     * @param reach how many tiles away the change can be seen
     * @param terrain whether the terrain changed, or else the track
     */
    private void markChanged(int x, int y, int reach, boolean terrain) {
        for (ZoomLevel zoom : ZoomLevel.values()) {
            int size = BlockFrame.tilesPerBlock(zoom);
            for (int row = Math.floorDiv(y - reach, size); row <= Math.floorDiv(y + reach, size); row++) {
                for (int column = Math.floorDiv(x - reach, size); column <= Math.floorDiv(x + reach, size); column++) {
                    Block block = blocks.get(new Position(zoom, column, row));
                    if (block == null) {
                        continue;
                    }
                    block.changes++;
                    if (terrain) {
                        block.terrainChanges++;
                        block.ground = null;
                    }
                }
            }
        }
    }

    /**
     * Takes over the blocks that were drawn since the last call, and lets the next ones be drawn.
     *
     * @return the parts of the map, in pixels of the zoom level shown last, that look different now
     */
    public List<Rectangle> collectFinished() {
        List<Rectangle> areas = new ArrayList<>();
        if (styleChanged) {
            styleChanged = false;
            areas.add(new Rectangle(0, 0, map.width() * shownZoom.tileSize(), map.height() * shownZoom.tileSize()));
        }
        for (Result result = results.poll(); result != null; result = results.poll()) {
            if (result.look() != look || closed) {
                continue;
            }
            inWork--;
            Position position = result.position();
            Block block = blocks.get(position);
            block.inWork = false;
            if (block.changes > 0 && result.terrainChanges() == block.terrainChanges) {
                block.ground = result.ground();
                block.groundUse = ++useCount;
            }
            if (result.changes() != block.changes) {
                // Something was built in the meantime: it is drawn again.
                continue;
            }
            block.drawnChanges = result.changes();
            if (result.image() == null) {
                continue;
            }
            block.image = result.image();
            if (position.zoom() == shownZoom) {
                areas.add(position.area());
            } else if (position.zoom() == ZoomLevel.FAR) {
                Rectangle area = position.area();
                int factor = shownZoom.tileSize() / ZoomLevel.FAR.tileSize();
                areas.add(new Rectangle(area.x * factor, area.y * factor, area.width * factor, area.height * factor));
            }
        }
        dropOldBlocks();
        startWork();
        return areas;
    }

    /**
     * Returns whether visible blocks are still missing or old.
     *
     * @return whether the visible part of the map will change without a change of the world
     */
    public boolean isVisiblePartUnfinished() {
        return visibleBlocks.stream().map(this::block).anyMatch(block -> block.drawnChanges != block.changes);
    }

    /** Lets blocks be drawn, as many as there are threads for, once the map is shown. */
    private void startWork() {
        while (!closed && shownVisible != null && inWork < mostInWork) {
            Position next = nextBlock();
            if (next == null) {
                if (inWork == 0) {
                    // Each painter holds about 25 MB of arrays.
                    look.painters.clear();
                }
                return;
            }
            Block block = block(next);
            block.inWork = true;
            inWork++;
            int size = BlockFrame.tilesPerBlock(next.zoom());
            TerrainSnapshot terrain = new TerrainSnapshot(map, next.column() * size, next.row() * size, size);
            Look drawnLook = look;
            int terrainChanges = block.terrainChanges;
            int changes = block.changes;
            BlockPainter.GroundImage ground = block.ground;
            threads.execute(() -> {
                Result result;
                try {
                    result = drawnLook.draw(next, terrain, terrainChanges, changes, ground);
                } catch (RuntimeException | Error exception) {
                    // The rest of the map is still worth drawing.
                    LOGGER.error(exception, "Could not draw the terrain block {}.", next);
                    result = new Result(drawnLook, next, terrainChanges, changes, null, null);
                }
                results.add(result);
            });
        }
    }

    /**
     * Returns the most urgent block that has to be drawn.
     *
     * @return the block, or {@code null} if there is none
     */
    private Position nextBlock() {
        for (Position position : visibleBlocks) {
            if (block(position).isWaiting()) {
                return position;
            }
        }
        for (Position position : mapBlocks) {
            // An old picture is good enough until this zoom level is shown.
            Block block = block(position);
            if (block.image == null && block.isWaiting()) {
                return position;
            }
        }
        for (Position position : marginBlocks) {
            if (block(position).isWaiting()) {
                return position;
            }
        }
        return null;
    }

    /** Forgets the pictures and grounds not used for the longest time if there are too many. */
    private void dropOldBlocks() {
        List<Map.Entry<Position, Block>> closer = blocks.entrySet().stream()
                .filter(entry -> entry.getKey().zoom() != ZoomLevel.FAR).toList();
        if (closer.size() > keptBlocks) {
            List<Position> needed = marginBlocks;
            closer.stream().filter(entry -> !entry.getValue().inWork && !needed.contains(entry.getKey()))
                    .sorted(Comparator.comparingLong(entry -> entry.getValue().lastUse))
                    .limit(closer.size() - keptBlocks).toList()
                    .forEach(entry -> blocks.remove(entry.getKey()));
        }
        List<Block> withGround = blocks.values().stream().filter(block -> block.ground != null)
                .sorted(Comparator.comparingLong(block -> block.groundUse)).toList();
        withGround.stream().limit(Math.max(0, withGround.size() - KEPT_GROUNDS)).forEach(block -> block.ground = null);
    }

    /**
     * Returns the number of pictures that are kept.
     *
     * @param zoom the zoom level
     * @return the number of its blocks with a picture
     */
    int pictureCount(ZoomLevel zoom) {
        return (int) blocks.entrySet().stream()
                .filter(entry -> entry.getKey().zoom() == zoom && entry.getValue().image != null).count();
    }

    /**
     * Paints a part of the map as well as it is known now.
     *
     * @param g draws in pixels of the map
     * @param region the part in pixels
     * @param zoom the zoom level
     */
    public void paint(Graphics g, Rectangle region, ZoomLevel zoom) {
        Rectangle part = region.intersection(
                new Rectangle(0, 0, map.width() * zoom.tileSize(), map.height() * zoom.tileSize()));
        for (Position position : positions(part, zoom)) {
            Rectangle area = position.area().intersection(part);
            Block block = blocks.get(position);
            if (block != null && block.image != null) {
                paintPart(g, block.image, area, position.area(), 1);
                continue;
            }
            // The farthest zoom level has all tiles of this block in one of its blocks.
            int factor = zoom.tileSize() / ZoomLevel.FAR.tileSize();
            Position farPosition = new Position(ZoomLevel.FAR, position.column() / factor, position.row() / factor);
            Block far = blocks.get(farPosition);
            if (far != null && far.image != null) {
                paintPart(g, far.image, area, farPosition.area(), factor);
            } else {
                paintPlain(g, area, zoom.tileSize());
            }
        }
    }

    /**
     * Paints a part of a picture, enlarged if necessary.
     *
     * @param g draws in pixels of the map
     * @param image the picture of a block
     * @param area the part of the map to paint
     * @param imageArea the area of the picture at its own zoom level
     * @param factor how much the picture is enlarged
     */
    private static void paintPart(Graphics g, BufferedImage image, Rectangle area, Rectangle imageArea, int factor) {
        // Whole pixels of the picture, so that neighboring parts fit together.
        int left = area.x / factor;
        int top = area.y / factor;
        int right = Math.ceilDiv(area.x + area.width, factor);
        int bottom = Math.ceilDiv(area.y + area.height, factor);
        Graphics clipped = g.create();
        try {
            clipped.clipRect(area.x, area.y, area.width, area.height);
            clipped.drawImage(image, left * factor, top * factor, right * factor, bottom * factor,
                    left - imageArea.x, top - imageArea.y, right - imageArea.x, bottom - imageArea.y, null);
        } finally {
            clipped.dispose();
        }
    }

    /**
     * Paints each tile in one color.
     *
     * @param g draws in pixels of the map
     * @param area the part of the map to paint
     * @param tileSize the width and height of a tile
     */
    private void paintPlain(Graphics g, Rectangle area, int tileSize) {
        for (int y = area.y / tileSize; y * tileSize < area.y + area.height; y++) {
            for (int x = area.x / tileSize; x * tileSize < area.x + area.width; x++) {
                Rectangle tile = new Rectangle(x * tileSize, y * tileSize, tileSize, tileSize).intersection(area);
                g.setColor(new Color(look.style.palette().plain(map.kindAt(x, y))));
                g.fillRect(tile.x, tile.y, tile.width, tile.height);
            }
        }
    }

    /** Stops the drawing. What is in work is thrown away. */
    @Override
    public void close() {
        closed = true;
        blocks.clear();
        results.clear();
    }
}
