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

package freerails.client;

import freerails.model.building.EngineShop;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.game.Rules;
import freerails.model.economy.Sentiment;
import freerails.model.operations.cargo.Cargo;
import freerails.model.operations.station.Station;
import freerails.model.operations.train.Engine;
import freerails.model.operations.train.Train;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Speed;
import freerails.model.terrain.Terrain;
import freerails.model.world.TerrainTile;
import freerails.model.terrain.city.City;
import freerails.model.track.TrackType;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Collection;
import java.util.Objects;

/**
 * The client's world as its views and controllers see it: a stable object that reads from the
 * client's current world. When the server's world replaces the client's within the same game
 * (a resync), only the target changes, so views and controllers keep their state.
 *
 * <p>A replacement must keep the data that is fixed for a game: the map size and the terrain,
 * track, cargo, and engine types. Views may read these once, at construction; everything else
 * they read when they need it. This view is never serialized.
 *
 * <p>The client replaces the world on its update thread while holding the update lock, so code that
 * reads data that changes during a game must hold that lock too, as it must for moves. Code that
 * reads only data fixed for a game may read without the lock; the target is volatile, so it always
 * sees a complete world.
 */
public final class ReplaceableWorld implements UnmodifiableWorld {

    @Serial
    private static final long serialVersionUID = 1L;

    private volatile UnmodifiableWorld world;

    /**
     * Creates a view of the supplied world.
     *
     * @param world the client's current world
     */
    public ReplaceableWorld(@NotNull UnmodifiableWorld world) {
        this.world = Objects.requireNonNull(world);
    }

    /**
     * Makes this view read from another world of the same game.
     *
     * @param world the world that replaces the current one
     */
    public void replace(@NotNull UnmodifiableWorld world) {
        this.world = Objects.requireNonNull(world);
    }

    // Everything is read from the current world.

    @Override
    public Collection<Engine> getEngines() {
        return world.getEngines();
    }

    @Override
    public Engine getEngine(int id) {
        return world.getEngine(id);
    }

    @Override
    public Collection<City> getCities() {
        return world.getCities();
    }

    @Override
    public City getCity(int id) {
        return world.getCity(id);
    }

    @Override
    public Collection<Cargo> getCargos() {
        return world.getCargos();
    }

    @Override
    public Cargo getCargo(int id) {
        return world.getCargo(id);
    }

    @Override
    public int getCargoIndex(int cargoId) {
        return world.getCargoIndex(cargoId);
    }

    @Override
    public Cargo getCargoAtIndex(int index) {
        return world.getCargoAtIndex(index);
    }

    @Override
    public Collection<Terrain> getTerrains() {
        return world.getTerrains();
    }

    @Override
    public Terrain getTerrain(int id) {
        return world.getTerrain(id);
    }

    @Override
    public Collection<TrackType> getTrackTypes() {
        return world.getTrackTypes();
    }

    @Override
    public TrackType getTrackType(int id) {
        return world.getTrackType(id);
    }

    @Override
    public int getTrackTypeIndex(int trackTypeId) {
        return world.getTrackTypeIndex(trackTypeId);
    }

    @Override
    public TrackType getTrackTypeAtIndex(int index) {
        return world.getTrackTypeAtIndex(index);
    }

    @Override
    public Collection<Train> getTrains(Player player) {
        return world.getTrains(player);
    }

    @Override
    public Train getTrain(Player player, int id) {
        return world.getTrain(player, id);
    }

    @Override
    public int getTrainIndex(Player player, int trainId) {
        return world.getTrainIndex(player, trainId);
    }

    @Override
    public int allocateTrainId(Player player) {
        return world.allocateTrainId(player);
    }

    @Override
    public int allocateStationId(Player player) {
        return world.allocateStationId(player);
    }

    @Override
    public Collection<Station> getStations(Player player) {
        return world.getStations(player);
    }

    @Override
    public Station getStation(Player player, int id) {
        return world.getStation(player, id);
    }

    @Override
    public Collection<EngineShop> getEngineShops(Player player) {
        return world.getEngineShops(player);
    }

    @Override
    public EngineShop getEngineShop(Player player, int id) {
        return world.getEngineShop(player, id);
    }

    @Override
    public Sentiment getSentiment() {
        return world.getSentiment();
    }

    @Override
    public Collection<Sentiment> getSentiments() {
        return world.getSentiments();
    }

    @Override
    public Rules getRules() {
        return world.getRules();
    }

    @Override
    public boolean boundsContain(IntPoint2D location) {
        return world.boundsContain(location);
    }

    @Override
    public Money getCurrentBalance(Player player) {
        return world.getCurrentBalance(player);
    }

    @Override
    public IntPoint2D getMapSize() {
        return world.getMapSize();
    }

    @Override
    public Player getPlayer(int i) {
        return world.getPlayer(i);
    }

    @Override
    public int getPlayerIndex(int playerId) {
        return world.getPlayerIndex(playerId);
    }

    @Override
    public Collection<Player> getPlayers() {
        return world.getPlayers();
    }

    @Override
    public TerrainTile getTile(IntPoint2D location) {
        return world.getTile(location);
    }

    @Override
    public Transaction getTransaction(Player player, int i) {
        return world.getTransaction(player, i);
    }

    @Override
    public Collection<Transaction> getTransactions(Player player) {
        return world.getTransactions(player);
    }

    @Override
    public Clock getClock() {
        return world.getClock();
    }

    @Override
    public boolean isCityGrowthEnabled() {
        return world.isCityGrowthEnabled();
    }

    @Override
    public Speed getSpeed() {
        return world.getSpeed();
    }

    @Override
    public void setSpeed(@NotNull Speed speed) {
        world.setSpeed(speed);
    }
}
