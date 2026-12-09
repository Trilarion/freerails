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

package freerails.model.track;

import freerails.util.Identifiable;
import freerails.model.economy.Money;
import freerails.model.terrain.TerrainCategory;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Defines a buildable track type, including its cost, terrain restrictions,
 * geometry rules, and optional station properties.
 */
public final class TrackType extends Identifiable {

    /**
     * Length of a straight track piece, in the units of booked track quantities. A track type's
     * purchasing price and yearly maintenance are given per this length.
     */
    public static final int LENGTH_OF_STRAIGHT_TRACK_PIECE = 200;

    private final String name;
    private final TrackCategory category;
    private final Set<TrackProperty> properties;
    private final Money yearlyMaintenance;
    private final Money purchasingPrice;
    private final Money fixedCost;
    private final Set<TerrainCategory> validTerrainCategories;
    private final Set<String> validTrackConfigurations;
    private final Set<TrackConfiguration> allValidTrackConfigurations;

    /**
     * Creates a track type from its persistent definition and derives its legal
     * configurations by rotating each configured template. Call {@link #validate()} to check
     * the properties and prices of a definition that comes from outside the program.
     *
     * @param id unique track type ID
     * @param name display name
     * @param category broad category of track
     * @param properties track properties such as single/double or bridge
     * @param yearlyMaintenance annual maintenance cost
     * @param purchasingPrice purchase/build price per length of a straight track piece
     * @param fixedCost one-off cost of each tile that gets this type, such as for a station,
     *                  bridge, or tunnel
     * @param validTerrainCategories terrain categories on which it may be built
     * @param validTrackConfigurations binary templates valid for this type
     * @throws NullPointerException if the name, category or a collection is null
     * @throws NumberFormatException if a configured template is not eight binary digits
     * @throws IllegalArgumentException if a configured template contains no direction
     */
    public TrackType(int id, String name, TrackCategory category, Set<TrackProperty> properties, Money yearlyMaintenance, Money purchasingPrice, Money fixedCost, Set<TerrainCategory> validTerrainCategories, Set<String> validTrackConfigurations) {
        super(id);
        this.name = Objects.requireNonNull(name, "name");
        this.category = Objects.requireNonNull(category, "category");
        this.properties = Set.copyOf(Objects.requireNonNull(properties, "properties"));
        this.yearlyMaintenance = yearlyMaintenance;
        this.purchasingPrice = purchasingPrice;
        this.fixedCost = fixedCost;
        this.validTerrainCategories = Set.copyOf(
                Objects.requireNonNull(validTerrainCategories, "validTerrainCategories"));
        this.validTrackConfigurations = Set.copyOf(
                Objects.requireNonNull(validTrackConfigurations, "validTrackConfigurations"));
        this.allValidTrackConfigurations = rotateTemplates(this.validTrackConfigurations);
    }

    /**
     * Derives the legal configurations by rotating each configured template.
     *
     * @param templates binary templates of the configurations
     * @return the immutable configurations, including all rotations
     * @throws NumberFormatException if a template is not eight binary digits
     * @throws IllegalArgumentException if a template contains no direction
     */
    private static Set<TrackConfiguration> rotateTemplates(Set<String> templates) {
        Set<TrackConfiguration> configurations = new HashSet<>();
        for (String trackTemplateString: templates) {
            int trackTemplate = TrackConfiguration.getFlatInstance(trackTemplateString).get8bitTemplate();
            if (trackTemplate == 0) {
                throw new IllegalArgumentException("Track configurations must contain at least one direction.");
            }
            int[] rotationsOfTrackTemplate = EightRotationsOfTrackPieceProducer.getRotations(trackTemplate);
            for (int i: rotationsOfTrackTemplate) {
                configurations.add(TrackConfiguration.from8bitTemplate(i));
            }
        }
        return Set.copyOf(configurations);
    }

    /**
     * Checks required property combinations and non-negative prices.
     *
     * @throws IllegalStateException if properties conflict or a cost is missing or negative
     */
    public void validate() {
        // must be single or double but not both
        if (hasProperty(TrackProperty.SINGLE)) {
            if (hasProperty(TrackProperty.DOUBLE)) {
                throw new IllegalStateException("Track type cannot be single and double.");
            }
        } else {
            if (!hasProperty(TrackProperty.DOUBLE)) {
                throw new IllegalStateException("Track type must be single or double.");
            }
        }
        // cannot be tunnel and bridge
        if (hasProperty(TrackProperty.TUNNEL) && hasProperty(TrackProperty.BRIDGE)) {
            throw new IllegalStateException("Track type cannot be bridge and tunnel.");
        }
        // maintenance, purchase price and fixed cost must be given and non-negative
        if (yearlyMaintenance == null || purchasingPrice == null || fixedCost == null
                || !(yearlyMaintenance.isNonNegative() && purchasingPrice.isNonNegative() && fixedCost.isNonNegative())) {
            throw new IllegalStateException("Maintenance, purchase price and fixed cost must be given and non-negative.");
        }
    }

    /**
     * Returns this type's display name.
     *
     * @return track type name
     */
    public String getName() {
        return name;
    }

    /**
     * Tests whether this type has a property.
     *
     * @param property property to test
     * @return {@code true} if the type has {@code property}
     */
    public boolean hasProperty(@NotNull TrackProperty property) {
        return properties.contains(property);
    }

    /**
     * Returns this type's properties.
     *
     * @return the immutable properties
     */
    public Set<TrackProperty> getProperties() {
        return properties;
    }

    /**
     * Returns the terrain categories on which this type may be built.
     *
     * @return the immutable terrain categories
     */
    public Set<TerrainCategory> getValidTerrainCategories() {
        return validTerrainCategories;
    }

    /**
     * Returns the configured binary templates from which the legal configurations are derived.
     *
     * @return the immutable templates, without their rotations
     */
    public Set<String> getTrackConfigurationTemplates() {
        return validTrackConfigurations;
    }

    /**
     * Returns the immutable legal configurations derived from the configured templates.
     *
     * @return legal configurations, including their rotations
     */
    public Set<TrackConfiguration> getValidTrackConfigurations() {
        return allValidTrackConfigurations;
    }

    /**
     * Returns this type's broad category.
     *
     * @return track category
     */
    public TrackCategory getCategory() {
        return category;
    }

    /**
     * Returns the annual maintenance cost for this type.
     *
     * @return annual maintenance amount
     */
    public Money getYearlyMaintenance() {
        return yearlyMaintenance;
    }

    /**
     * Returns the purchase price for this type.
     *
     * @return purchasing price
     */
    public Money getPurchasingPrice() {
        return purchasingPrice;
    }

    /**
     * Returns the one-off cost of each tile that gets this type, such as for building a
     * station, bridge, or tunnel. It is paid in addition to the purchase price.
     *
     * @return fixed cost per tile
     */
    public Money getFixedCost() {
        return fixedCost;
    }

    /**
     * Returns the station's exclusion radius based on its name.
     *
     * @return radius for depot, station, or terminal
     * @throws RuntimeException if this type is not a recognized station type
     */
    public int getStationRadius() {
        return switch (name) {
            case "depot" -> 1;
            case "station" -> 2;
            case "terminal" -> 3;
            default -> throw new RuntimeException("Not a station");
        };
    }

    /**
     * Tests whether this type belongs to the station category.
     *
     * @return {@code true} for a station type
     */
    public boolean isStation() {
        return category.equals(TrackCategory.STATION);
    }

    /**
     * Returns the station types among some track types.
     *
     * @param trackTypes the track types, for instance all of a world
     * @return the station types, in the order of {@code trackTypes}
     */
    public static List<TrackType> stationTypes(Collection<TrackType> trackTypes) {
        return trackTypes.stream().filter(TrackType::isStation).toList();
    }

    /**
     * Tests whether this type represents double track.
     *
     * @return {@code true} if the double-track property is present
     */
    public boolean isDouble() {
        return hasProperty(TrackProperty.DOUBLE);
    }

    /**
     * Tests whether a configuration is among this type's permitted geometries.
     *
     * @param config configuration to check
     * @return {@code true} if the configuration is legal
     */
    public boolean trackPieceIsLegal(TrackConfiguration config) {
        return allValidTrackConfigurations.contains(config);
    }

    /**
     * Tests legality of a configuration supplied as an 8-bit directional mask.
     *
     * @param template encoded track configuration
     * @return {@code true} if the configuration is legal for this type
     * @throws IndexOutOfBoundsException if the template is outside 0 through 255
     */
    public boolean testTrackPieceLegality(int template) {
        TrackConfiguration trackConfiguration = TrackConfiguration.from8bitTemplate(template);
        return trackPieceIsLegal(trackConfiguration);
    }

    /**
     * Tests whether this type may be built on a terrain category.
     *
     * @param terrainCategory terrain category to check
     * @return {@code true} if this category is permitted
     */
    public boolean canBuildOnThisTerrainType(TerrainCategory terrainCategory) {
        return validTerrainCategories.contains(terrainCategory);
    }
}
