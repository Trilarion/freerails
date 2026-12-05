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

import freerails.client.ClientProperties;
import freerails.client.session.GameSessionImpl;
import freerails.client.session.MoveDispatcher;
import freerails.client.session.TestMoveReceiver;
import freerails.client.render.asset.GraphicsAssets;
import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.List;

/**
 * Tests when the JavaFX client swaps a resynchronized world into its existing views.
 */
public class GameClientTest extends TestCase {

    private World world;
    private GameSessionImpl gameSession;

    /**
     * Creates the current game of the client.
     */
    @Override
    protected void setUp() {
        world = MapFixtureFactory2.getCopy();
        gameSession = new GameSessionImpl(new ClientProperties(), world, world.getPlayer(0),
                new TestMoveReceiver(world), message -> {
                }, new MoveDispatcher());
    }

    /**
     * Tests that a world of the same game replaces the current one in place.
     */
    public void testSameGameIsReplacedInPlace() {
        assertTrue(GameClient.canReplaceInPlace(gameSession, graphicsAssets(true), MapFixtureFactory2.getCopy()));
    }

    /**
     * Tests that the views are rebuilt before the first game and when the renderers do not fit.
     */
    public void testRebuildsWithoutGameOrFittingRenderers() {
        World other = MapFixtureFactory2.getCopy();
        assertFalse(GameClient.canReplaceInPlace(null, graphicsAssets(true), other));
        assertFalse(GameClient.canReplaceInPlace(gameSession, null, other));
        assertFalse(GameClient.canReplaceInPlace(gameSession, graphicsAssets(false), other));
    }

    /**
     * Tests that the views are rebuilt for another map size or without the local player.
     */
    public void testRebuildsForOtherMapOrPlayer() {
        Player player = gameSession.getPlayer();
        IntPoint2D size = world.getMapSize();
        IntPoint2D otherSize = new IntPoint2D(size.x() + 1, size.y());
        Player renamed = new Player(player.getId(), player.getName() + "2");

        assertFalse(GameClient.canReplaceInPlace(gameSession, graphicsAssets(true), world(otherSize, List.of(player))));
        assertFalse(GameClient.canReplaceInPlace(gameSession, graphicsAssets(true), world(size, List.of())));
        assertFalse(GameClient.canReplaceInPlace(gameSession, graphicsAssets(true), world(size, List.of(renamed))));
        assertTrue(GameClient.canReplaceInPlace(gameSession, graphicsAssets(true), world(size, List.of(player))));
    }

    private static GraphicsAssets graphicsAssets(boolean fits) {
        return (GraphicsAssets) Proxy.newProxyInstance(GraphicsAssets.class.getClassLoader(),
                new Class<?>[]{GraphicsAssets.class}, (proxy, method, args) -> {
                    if (method.getName().equals("validate")) {
                        return fits;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static UnmodifiableWorld world(IntPoint2D mapSize, Collection<Player> players) {
        return (UnmodifiableWorld) Proxy.newProxyInstance(UnmodifiableWorld.class.getClassLoader(),
                new Class<?>[]{UnmodifiableWorld.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getMapSize" -> mapSize;
                    case "getPlayers" -> players;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
