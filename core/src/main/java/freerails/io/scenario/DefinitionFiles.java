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

package freerails.io.scenario;

import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoCategory;
import freerails.model.cargo.CargoConsumption;
import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.city.City;
import freerails.model.economy.Money;
import freerails.model.economy.Sentiment;
import freerails.model.game.Rules;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;
import freerails.model.train.Engine;
import freerails.util.geometry.IntArray2D;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Set;

/**
 * The content of the scenario files. The records mirror the JSON: they are independent of the model
 * classes, so that changing those does not silently change the format. {@code of} converts a
 * model value to its record, and {@code toModel} converts it back; the latter throws an
 * {@link IllegalArgumentException} if a value is missing. Numbers and truth values are objects, so
 * that a missing one is noticed.
 */
final class DefinitionFiles {

    /** Prevents instantiation of this utility class. */
    private DefinitionFiles() {}

    /**
     * Returns a value that has to be in the file.
     *
     * @param value the value, or null if the file does not have it
     * @param property the name of the property
     * @param <T> the type of the value
     * @return the value
     * @throws IllegalArgumentException if the value is missing
     */
    private static <T> T require(T value, String property) {
        if (value == null) {
            throw new IllegalArgumentException(property + " is missing");
        }
        return value;
    }

    /**
     * An engine.
     *
     * @param id the engine id
     * @param name the display name
     * @param price the price
     * @param upkeep the upkeep
     * @param maximumSpeed the maximum speed
     * @param maximumThrust the maximum thrust
     */
    record EngineEntry(Integer id, String name, Long price, Long upkeep, Integer maximumSpeed,
                       Integer maximumThrust) {

        static EngineEntry of(Engine engine) {
            return new EngineEntry(engine.getId(), engine.getName(), engine.getPrice().amount(),
                    engine.getUpkeep().amount(), engine.getMaximumSpeed(), engine.getMaximumThrust());
        }

        Engine toModel() {
            return new Engine(require(id, "id"), require(name, "name"), new Money(require(price, "price")),
                    new Money(require(upkeep, "upkeep")), require(maximumSpeed, "maximumSpeed"),
                    require(maximumThrust, "maximumThrust"));
        }
    }

    /**
     * A city.
     *
     * @param id the city id
     * @param name the display name
     * @param location the tile
     */
    record CityEntry(Integer id, String name, LocationEntry location) {

        static CityEntry of(City city) {
            return new CityEntry(city.getId(), city.getName(),
                    new LocationEntry(city.getLocation().x(), city.getLocation().y()));
        }

        City toModel() {
            return new City(require(id, "id"), require(name, "name"), require(location, "location").toModel());
        }
    }

    /**
     * The location of a tile.
     *
     * @param x the column
     * @param y the row
     */
    record LocationEntry(Integer x, Integer y) {

        IntPoint2D toModel() {
            return new IntPoint2D(require(x, "x"), require(y, "y"));
        }
    }

    /**
     * A cargo type.
     *
     * @param id the cargo id
     * @param name the display name
     * @param category the category
     * @param unitWeight the weight of a unit
     */
    record CargoTypeEntry(Integer id, String name, CargoCategory category, Integer unitWeight) {

        static CargoTypeEntry of(Cargo cargo) {
            return new CargoTypeEntry(cargo.getId(), cargo.getName(), cargo.getCategory(), cargo.getUnitWeight());
        }

        Cargo toModel() {
            return new Cargo(require(id, "id"), require(name, "name"), require(category, "category"),
                    require(unitWeight, "unitWeight"));
        }
    }

    /**
     * A terrain type.
     *
     * @param id the terrain type id
     * @param name the display name
     * @param category the category
     * @param trackConstructionCostPerMile the right-of-way cost
     * @param industryBuildCost the cost of building it, or null if players cannot build it
     * @param productions the produced cargo
     * @param conversions the converted cargo
     * @param consumptions the consumed cargo
     * @param variants the number of variants, or null for one
     */
    record TerrainEntry(Integer id, String name, TerrainCategory category, Long trackConstructionCostPerMile,
                        Long industryBuildCost, List<ProductionEntry> productions,
                        List<ConversionEntry> conversions, List<ConsumptionEntry> consumptions, Integer variants) {

        static TerrainEntry of(Terrain terrain) {
            Money buildCost = terrain.getIndustryBuildCost();
            return new TerrainEntry(terrain.getId(), terrain.getName(), terrain.getCategory(),
                    terrain.getTrackConstructionCostPerMile().amount(), buildCost == null ? null : buildCost.amount(),
                    terrain.getProductions().stream()
                            .map(value -> new ProductionEntry(value.cargoId(), value.rate())).toList(),
                    terrain.getConversions().stream()
                            .map(value -> new ConversionEntry(value.sourceCargoId(), value.productCargoId(),
                                    value.conversionRate())).toList(),
                    terrain.getConsumptions().stream()
                            .map(value -> new ConsumptionEntry(value.cargoId(), value.prerequisite())).toList(),
                    terrain.getVariants());
        }

        Terrain toModel() {
            return new Terrain(require(id, "id"), require(name, "name"), require(category, "category"),
                    new Money(require(trackConstructionCostPerMile, "trackConstructionCostPerMile")),
                    industryBuildCost == null ? null : new Money(industryBuildCost),
                    require(productions, "productions").stream().map(ProductionEntry::toModel).toList(),
                    require(conversions, "conversions").stream().map(ConversionEntry::toModel).toList(),
                    require(consumptions, "consumptions").stream().map(ConsumptionEntry::toModel).toList(),
                    variants == null ? 1 : variants);
        }
    }

    /**
     * Cargo that a terrain type produces.
     *
     * @param cargoId the cargo id
     * @param rate the amount
     */
    record ProductionEntry(Integer cargoId, Double rate) {

        CargoProduction toModel() {
            return new CargoProduction(require(cargoId, "cargoId of a production"),
                    require(rate, "rate of a production"));
        }
    }

    /**
     * Cargo that a terrain type converts.
     *
     * @param sourceCargoId the id of the delivered cargo
     * @param productCargoId the id of the resulting cargo
     * @param conversionRate the resulting amount per delivered amount
     */
    record ConversionEntry(Integer sourceCargoId, Integer productCargoId, Double conversionRate) {

        CargoConversion toModel() {
            return new CargoConversion(require(sourceCargoId, "sourceCargoId of a conversion"),
                    require(productCargoId, "productCargoId of a conversion"),
                    require(conversionRate, "conversionRate of a conversion"));
        }
    }

    /**
     * Cargo that a terrain type consumes.
     *
     * @param cargoId the cargo id
     * @param prerequisite the number of tiles needed for the demand
     */
    record ConsumptionEntry(Integer cargoId, Integer prerequisite) {

        CargoConsumption toModel() {
            return new CargoConsumption(require(cargoId, "cargoId of a consumption"),
                    require(prerequisite, "prerequisite of a consumption"));
        }
    }

    /**
     * A public sentiment.
     *
     * @param id the sentiment id
     * @param name the display name
     * @param rate the rate
     */
    record SentimentEntry(Integer id, String name, Double rate) {

        static SentimentEntry of(Sentiment sentiment) {
            return new SentimentEntry(sentiment.getId(), sentiment.getName(), sentiment.getRate());
        }

        Sentiment toModel() {
            return new Sentiment(require(id, "id"), require(name, "name"), require(rate, "rate"));
        }
    }

    /**
     * A track type, without the values derived from its definition.
     *
     * @param id the track type id
     * @param name the display name
     * @param category the category
     * @param properties the properties, such as single, double, or bridge
     * @param yearlyMaintenance the yearly maintenance cost
     * @param purchasingPrice the price per length of a straight track piece
     * @param fixedCost the one-off cost of each tile that gets this type
     * @param validTerrainCategories the terrain categories on which it may be built
     * @param validTrackConfigurations the binary templates valid for this type
     */
    record TrackTypeEntry(Integer id, String name, TrackCategory category, Set<TrackProperty> properties,
                          Long yearlyMaintenance, Long purchasingPrice, Long fixedCost,
                          Set<TerrainCategory> validTerrainCategories, Set<String> validTrackConfigurations) {

        static TrackTypeEntry of(TrackType type) {
            return new TrackTypeEntry(type.getId(), type.getName(), type.getCategory(), type.getProperties(),
                    type.getYearlyMaintenance().amount(), type.getPurchasingPrice().amount(),
                    type.getFixedCost().amount(), type.getValidTerrainCategories(),
                    type.getTrackConfigurationTemplates());
        }

        TrackType toModel() {
            TrackType type = new TrackType(require(id, "id"), require(name, "name"), require(category, "category"),
                    require(properties, "properties"), new Money(require(yearlyMaintenance, "yearlyMaintenance")),
                    new Money(require(purchasingPrice, "purchasingPrice")),
                    new Money(require(fixedCost, "fixedCost")),
                    require(validTerrainCategories, "validTerrainCategories"),
                    require(validTrackConfigurations, "validTrackConfigurations"));
            type.validate();
            return type;
        }
    }

    /**
     * The game rules.
     *
     * @param canConnectToOtherPlayersTracks whether players may connect to the track of others
     * @param mustStayConnectedToExistingTrack whether new track has to connect to existing track
     * @param canRemoveOtherPlayersTracks whether players may remove the track of others
     */
    record RulesEntry(Boolean canConnectToOtherPlayersTracks, Boolean mustStayConnectedToExistingTrack,
                      Boolean canRemoveOtherPlayersTracks) {

        static RulesEntry of(Rules rules) {
            return new RulesEntry(rules.canConnectToOtherPlayersTracks(), rules.mustStayConnectedToExistingTrack(),
                    rules.canRemoveOtherPlayersTracks());
        }

        Rules toModel() {
            return new Rules(require(canConnectToOtherPlayersTracks, "canConnectToOtherPlayersTracks"),
                    require(mustStayConnectedToExistingTrack, "mustStayConnectedToExistingTrack"),
                    require(canRemoveOtherPlayersTracks, "canRemoveOtherPlayersTracks"));
        }
    }

    /**
     * The terrain map.
     *
     * @param width the number of columns
     * @param height the number of rows
     * @param values the terrain type ids, row by row
     */
    record MapEntry(Integer width, Integer height, int[] values) {

        static MapEntry of(IntArray2D map) {
            int[] values = new int[map.getWidth() * map.getHeight()];
            for (int i = 0; i < values.length; i++) {
                values[i] = map.get(i % map.getWidth(), i / map.getWidth());
            }
            return new MapEntry(map.getWidth(), map.getHeight(), values);
        }

        IntArray2D toModel() {
            require(values, "values");
            if ((long) require(width, "width") * require(height, "height") != values.length) {
                throw new IllegalArgumentException(values.length + " values do not fit " + width + " x " + height
                        + " tiles");
            }
            IntArray2D map = new IntArray2D(width, height);
            for (int i = 0; i < values.length; i++) {
                map.set(i % width, i / width, values[i]);
            }
            return map;
        }
    }

    /**
     * The simulation clock.
     *
     * @param startYear the year at time 0
     * @param ticksPerYear the number of ticks per year
     * @param currentTime the current time
     */
    record ClockEntry(Integer startYear, Integer ticksPerYear, TimeEntry currentTime) {

        static ClockEntry of(Clock clock) {
            return new ClockEntry(clock.getStartYear(), clock.getTicksPerYear(),
                    new TimeEntry(clock.getCurrentTime().ticks()));
        }

        Clock toModel() {
            int ticks = require(require(currentTime, "currentTime").ticks(), "ticks of currentTime");
            if (require(ticksPerYear, "ticksPerYear") <= 0) {
                throw new IllegalArgumentException("ticksPerYear must be positive");
            }
            return new Clock(require(startYear, "startYear"), ticksPerYear, new Time(ticks));
        }
    }

    /**
     * A time.
     *
     * @param ticks the number of ticks
     */
    record TimeEntry(Integer ticks) {}
}
