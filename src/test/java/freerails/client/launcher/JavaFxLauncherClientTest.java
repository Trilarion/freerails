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

package freerails.client.launcher;

import freerails.client.ClientProperties;
import freerails.client.ModelRootImpl;
import freerails.client.receiver.MoveChainFork;
import freerails.client.receiver.TestMoveReceiver;
import freerails.client.renderer.RendererRoot;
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
public class JavaFxLauncherClientTest extends TestCase {

    private World world;
    private ModelRootImpl modelRoot;

    /**
     * Creates the current game of the client.
     */
    @Override
    protected void setUp() {
        world = MapFixtureFactory2.getCopy();
        modelRoot = new ModelRootImpl(new ClientProperties(), world, world.getPlayer(0),
                new TestMoveReceiver(world), message -> {
                }, new MoveChainFork());
    }

    /**
     * Tests that a world of the same game replaces the current one in place.
     */
    public void testSameGameIsReplacedInPlace() {
        assertTrue(JavaFxLauncherClient.canReplaceInPlace(modelRoot, rendererRoot(true), MapFixtureFactory2.getCopy()));
    }

    /**
     * Tests that the views are rebuilt before the first game and when the renderers do not fit.
     */
    public void testRebuildsWithoutGameOrFittingRenderers() {
        World other = MapFixtureFactory2.getCopy();
        assertFalse(JavaFxLauncherClient.canReplaceInPlace(null, rendererRoot(true), other));
        assertFalse(JavaFxLauncherClient.canReplaceInPlace(modelRoot, null, other));
        assertFalse(JavaFxLauncherClient.canReplaceInPlace(modelRoot, rendererRoot(false), other));
    }

    /**
     * Tests that the views are rebuilt for another map size or without the local player.
     */
    public void testRebuildsForOtherMapOrPlayer() {
        Player player = modelRoot.getPlayer();
        IntPoint2D size = world.getMapSize();
        IntPoint2D otherSize = new IntPoint2D(size.x() + 1, size.y());
        Player renamed = new Player(player.getId(), player.getName() + "2");

        assertFalse(JavaFxLauncherClient.canReplaceInPlace(modelRoot, rendererRoot(true), world(otherSize, List.of(player))));
        assertFalse(JavaFxLauncherClient.canReplaceInPlace(modelRoot, rendererRoot(true), world(size, List.of())));
        assertFalse(JavaFxLauncherClient.canReplaceInPlace(modelRoot, rendererRoot(true), world(size, List.of(renamed))));
        assertTrue(JavaFxLauncherClient.canReplaceInPlace(modelRoot, rendererRoot(true), world(size, List.of(player))));
    }

    private static RendererRoot rendererRoot(boolean fits) {
        return (RendererRoot) Proxy.newProxyInstance(RendererRoot.class.getClassLoader(),
                new Class<?>[]{RendererRoot.class}, (proxy, method, args) -> {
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
