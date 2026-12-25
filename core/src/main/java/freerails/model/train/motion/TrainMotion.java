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

/*
 *
 */
package freerails.model.train.motion;

import freerails.model.map.PathOnTiles;
import freerails.model.map.TilePosition;
import freerails.util.collections.Pair;
import freerails.util.geometry.IntPoint2D;
import freerails.model.simulation.Activity;
import freerails.model.map.TileTransition;
import freerails.model.map.PathIterator;
import freerails.model.map.MapConstants;

import java.io.InvalidObjectException;
import java.io.Serial;
import java.io.ObjectStreamException;
import java.util.ArrayList;

/**
 * This immutable class provides methods that return a train's position and
 * speed at any time within an interval. An instance of this class will be
 * stored on the world object for each train rather the train's position. The
 * reasons for this are as follows.
 *
 * <ol type="i">
 * <li> It decouples the number of game updates per second and number of frames
 * per second shown by the client. If the train's position were stored on the
 * world object, it would get updated each game tick. But this would mean that
 * if the game was being updated 10 times per second, even if the client was
 * displaying 50 FPS, the train's motion would still appear jerky since its
 * position would only change 10 times per second. </li>
 * <li>
 *
 * It makes supporting low bandwidth networks easier since it allows the server
 * to send updates less frequently. </li>
 * </ol>
 *
 * @see freerails.model.map.PathOnTiles
 * @see CompositeMotion
 */
public class TrainMotion extends Activity<TrainPositionOnMap> {

    @Serial
    private static final long serialVersionUID = 1L;
    private final double duration, distanceEngineWillTravel;
    private final double initialPosition;
    private final PathOnTiles path;
    private final Motion speeds;
    private final int trainLength;
    private final TrainState trainState;
    private final int modelUnitsPerTile;

    private static final int LEGACY_MODEL_UNITS_PER_TILE = 30;

    /**
     * Calculates the motion profile for a train advancing one track segment.
     *
     * @param segmentLength distance of the next track segment in model units
     * @param currentSpeed train speed at the start of the segment
     * @param wagonCount number of wagons in the consist
     * @param detailedAcceleration whether to model acceleration and cruise for the segment
     * @return the motion profile for the next segment
     */
    public static Motion calculateMotionForNextSegment(double segmentLength, double currentSpeed, int wagonCount,
            boolean detailedAcceleration) {
        double topSpeed = topSpeed(wagonCount);

        if (!detailedAcceleration) {
            return ConstantAccelerationMotion.fromSpeedAccelerationDistance(topSpeed, 0, segmentLength);
        }

        double acceleration = MapConstants.MODEL_UNITS_PER_TILE / 60.0d / (wagonCount + 1);
        Motion newSpeeds;
        if (currentSpeed < topSpeed) {
            double t = (topSpeed - currentSpeed) / acceleration;
            Motion accelerate = ConstantAccelerationMotion.fromSpeedAccelerationTime(currentSpeed, acceleration, t);
            t = segmentLength / topSpeed + 1;
            Motion cruise = ConstantAccelerationMotion.fromSpeedAccelerationTime(topSpeed, 0, t);
            newSpeeds = new CompositeMotion(accelerate, cruise);
        } else {
            double t = segmentLength / topSpeed + 1;
            newSpeeds = ConstantAccelerationMotion.fromSpeedAccelerationTime(topSpeed, 0, t);
        }

        return newSpeeds;
    }

    /**
     * Creates a moving train activity along a tile path.
     *
     * @param path complete route available to the train
     * @param engineStep number of transitions from the path start to the engine
     * @param trainLength train length in map-distance units
     * @param speeds motion profile for the engine along the route
     * @throws IllegalArgumentException if the train length is outside the supported
     *         range, its initial route position is too short, or the motion profile
     *         does not cover the remaining route
     * @throws ArrayIndexOutOfBoundsException if {@code engineStep} exceeds the path's step count
     */

    public TrainMotion(PathOnTiles path, int engineStep, int trainLength, Motion speeds) {
        if (trainLength < TrainConstants.WAGON_LENGTH || trainLength > TrainConstants.MAX_TRAIN_LENGTH)
            throw new IllegalArgumentException();
        this.path = path;
        this.speeds = speeds;
        this.trainLength = trainLength;
        modelUnitsPerTile = MapConstants.MODEL_UNITS_PER_TILE;

        if (engineStep > path.steps()) throw new ArrayIndexOutOfBoundsException(String.valueOf(engineStep));

        initialPosition = path.getDistance(engineStep);
        if (initialPosition < trainLength)
            throw new IllegalArgumentException("The engine's initial position is not far enough along the path for " + "the train's initial position to be specified.");
        double totalPathDistance = path.getTotalDistance();
        distanceEngineWillTravel = totalPathDistance - initialPosition;
        if (distanceEngineWillTravel > speeds.getTotalDistance())
            throw new IllegalArgumentException("The train's speed is not defined for the whole of the journey.");

        if (distanceEngineWillTravel == 0) {
            duration = 0.0d;
        } else {
            double tempDuration = speeds.calculateTimeAtDistance(distanceEngineWillTravel);
            while (speeds.calculateDistanceAtTime(tempDuration) - distanceEngineWillTravel > 0) {
                tempDuration -= Math.ulp(tempDuration);
            }
            duration = tempDuration;
        }

        trainState = TrainState.READY;
        sanityCheck();
    }

    /**
     * Creates a stationary train activity with the supplied status and duration.
     *
     * @param path path containing the train
     * @param trainLength train length in map-distance units
     * @param duration activity duration
     * @param act train state during the activity
     */
    public TrainMotion(PathOnTiles path, int trainLength, double duration, TrainState act) {
        this.path = path;
        this.trainLength = trainLength;
        modelUnitsPerTile = MapConstants.MODEL_UNITS_PER_TILE;
        trainState = act;
        distanceEngineWillTravel = 0;
        initialPosition = path.getTotalDistance();
        speeds = ConstantAccelerationMotion.STOPPED;
        this.duration = duration;
    }

    /**
     * Creates a train motion from the supplied values.
     *
     * @param activity the activity
     * @param startTime the start time
     */
    private TrainMotion(TrainMotion activity, double startTime) {
        super(startTime);
        duration = activity.duration;
        distanceEngineWillTravel = activity.distanceEngineWillTravel;
        initialPosition = activity.initialPosition;
        path = activity.path;
        speeds = activity.speeds;
        trainLength = activity.trainLength;
        trainState = activity.trainState;
        modelUnitsPerTile = MapConstants.MODEL_UNITS_PER_TILE;
    }

    /**
     * Creates a train motion from the supplied values.
     *
     * @param duration the duration
     * @param distanceEngineWillTravel the distance engine will travel
     * @param initialPosition the initial position
     * @param path the path to use
     * @param speeds the speeds
     * @param trainLength the train length
     * @param trainState the train state
     * @param startTime the start time
     */
    private TrainMotion(double duration, double distanceEngineWillTravel, double initialPosition,
                        PathOnTiles path, Motion speeds, int trainLength, TrainState trainState, double startTime) {
        super(startTime);
        this.duration = duration;
        this.distanceEngineWillTravel = distanceEngineWillTravel;
        this.initialPosition = initialPosition;
        this.path = path;
        this.speeds = speeds;
        this.trainLength = trainLength;
        this.trainState = trainState;
        modelUnitsPerTile = MapConstants.MODEL_UNITS_PER_TILE;
    }

    /**
     * Returns the canonical form of this object after deserialization.
     *
     * @return the read resolve
     * @throws ObjectStreamException if the operation cannot be completed
     */
    @Serial
    private Object readResolve() throws ObjectStreamException {
        if (modelUnitsPerTile == MapConstants.MODEL_UNITS_PER_TILE) {
            return this;
        }
        if (modelUnitsPerTile != 0) {
            throw new InvalidObjectException("Unsupported model distance scale: " + modelUnitsPerTile);
        }
        double conversionFactor = (double) MapConstants.MODEL_UNITS_PER_TILE / LEGACY_MODEL_UNITS_PER_TILE;
        return new TrainMotion(duration, distanceEngineWillTravel * conversionFactor,
                initialPosition * conversionFactor, path,
                new DistanceScaledMotion(speeds, conversionFactor),
                (int) Math.round(trainLength * conversionFactor), trainState, getStartTime());
    }

    /**
     * Returns this train motion with start time replaced.
     *
     * @param startTime the start time
     * @return the with start time
     */
    @Override
    public TrainMotion withStartTime(double startTime) {
        return new TrainMotion(this, startTime);
    }

    /**
     * Verifies that the train remains on the path at the activity's end.
     *
     * @throws IllegalStateException if the train extends beyond the available path
     */
    private void sanityCheck() {
        double offset = calcOffSet(duration);
        double totalLength = path.getTotalDistance();
        double trainLengthDouble = trainLength;
        if (totalLength < offset + trainLengthDouble)
            throw new IllegalStateException(offset + " + " + trainLengthDouble + " > " + totalLength);
    }

    /**
     * Calculates the distance from the path start to the rear of the train at time {@code t}.
     *
     * @param t elapsed time in this activity
     * @return path distance at the train's rear
     */
    private double calcOffSet(double t) {
        return getDistance(t) + initialPosition - trainLength;
    }

    /**
     * Validates that a time lies within this activity.
     *
     * @param t elapsed time
     * @throws IllegalArgumentException if time is outside the activity interval
     */
    private void checkT(double t) {
        if (t < 0.0d || t > duration) throw new IllegalArgumentException("t=" + t + ", but duration=" + duration);
    }

    /** Returns the duration of this train activity. */
    @Override
    public double getDuration() {
        return duration;
    }

    /** Compares the train length, path, and motion profile. */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof TrainMotion trainMotion)) return false;

        if (trainLength != trainMotion.trainLength) return false;
        if (!path.equals(trainMotion.path)) return false;
        return speeds.equals(trainMotion.speeds);
    }

    /**
     * Returns the engine's distance along the track since this motion began.
     *
     * @param t elapsed time in this activity
     * @return engine distance traveled since the start of this motion
     * @throws IllegalArgumentException if {@code t} is outside the activity interval
     */
    public double getDistance(double t) {
        checkT(t);
        t = Math.min(t, speeds.getTotalTime());
        return speeds.calculateDistanceAtTime(t);
    }

    /** Returns the final track position encoded by the route. */
    public TilePosition getFinalPosition() {
        return path.getFinalPosition();
    }

    /** Returns the speed at the end of the underlying motion profile. */
    public double getSpeedAtEnd() {
        double finalT = speeds.getTotalTime();
        return speeds.calculateSpeedAtTime(finalT);
    }

    /**
     * Returns the train's position at the specified elapsed time.
     *
     * @param time elapsed time in this activity
     * @return the train's head-to-tail model position with its speed and state
     * @throws IllegalArgumentException if the underlying motion rejects the time
     */
    @Override
    public TrainPositionOnMap getStateAtTime(double time) {
        checkT(time);
        time = Math.min(time, speeds.getTotalTime());
        double offset = calcOffSet(time);
        Pair<PathIterator, Integer> pathIt = path.subPath(offset, trainLength);
        double speed = speeds.calculateSpeedAtTime(time);
        double acceleration = speeds.calculateAccelerationAtTime(time);
        return TrainPositionOnMap.createInSameDirectionAsPathReversed(pathIt, speed, acceleration, trainState);
    }

    /**
     * Returns the portion of the route occupied by the train at the specified time.
     *
     * @param t elapsed time in this activity
     * @return path transitions spanning the train's occupied route
     * @throws IllegalArgumentException if {@code t} is outside the activity interval
     */
    public PathOnTiles getTiles(double t) {
        checkT(t);
        t = Math.min(t, speeds.getTotalTime());
        double start = calcOffSet(t);
        double end = start + trainLength;
        ArrayList<TileTransition> tileTransitions = new ArrayList<>();
        double distanceSoFar = 0;

        int stepsBeforeStart = 0;
        int stepsAfterEnd = 0;

        for (int i = 0; i < path.steps(); i++) {
            if (distanceSoFar > end) stepsAfterEnd++;

            TileTransition tileTransition = path.getStep(i);
            distanceSoFar += tileTransition.getLength();

            if (distanceSoFar < start) stepsBeforeStart++;
        }

        int lastStep = path.steps() - stepsAfterEnd;
        for (int i = stepsBeforeStart; i < lastStep; i++) {
            tileTransitions.add(path.getStep(i));
        }

        IntPoint2D p = path.getStart();
        int x = p.x();
        int y = p.y();
        for (int i = 0; i < stepsBeforeStart; i++) {
            TileTransition tileTransition = path.getStep(i);
            x += tileTransition.deltaX;
            y += tileTransition.deltaY;
        }

        IntPoint2D startPoint = new IntPoint2D(x, y);

        return new PathOnTiles(startPoint, tileTransitions);
    }

    /** Returns the train length in map-distance units. */
    public int getTrainLength() {
        return trainLength;
    }

    /** Returns a hash code based on the path, motion profile, and train length. */
    @Override
    public int hashCode() {
        int result;
        result = path.hashCode();
        result = 29 * result + speeds.hashCode();
        result = 29 * result + trainLength;
        return result;
    }

    /** Returns the route path used by this activity. */
    public PathOnTiles getPath() {
        return path;
    }

    /**
     * Returns the motion profile of the engine along the path.
     *
     * @return the motion profile
     */
    public Motion getSpeeds() {
        return speeds;
    }

    /**
     * Restores a train motion from its stored values, exactly as they were, without calculating
     * the duration again.
     *
     * @param path the path of the train
     * @param initialPosition the distance of the engine from the start of the path at the start
     * @param trainLength the train length in map-distance units
     * @param speeds the motion profile of the engine
     * @param duration the duration of the motion
     * @param trainState the state of the train during the motion
     * @param startTime the time the motion starts
     * @return the train motion
     */
    public static TrainMotion restore(PathOnTiles path, double initialPosition, int trainLength, Motion speeds,
                                      double duration, TrainState trainState, double startTime) {
        return new TrainMotion(duration, path.getTotalDistance() - initialPosition, initialPosition, path, speeds,
                trainLength, trainState, startTime);
    }

    /** Returns the train state during this activity. */
    public TrainState getTrainState() {
        return trainState;
    }

    /**
     * Returns the speed a train reaches on a free route.
     *
     * @param wagonCount number of wagons in the consist
     * @return the top speed in model units per tick
     */
    public static double topSpeed(int wagonCount) {
        return MapConstants.MODEL_UNITS_PER_TILE / 3.0d / (wagonCount + 1);
    }

    /**
     * Returns whether this activity moves the train, as opposed to keeping it stationary.
     *
     * @return {@code true} if the train travels during this activity
     */
    public boolean isMovement() {
        return trainState == TrainState.READY && getDuration() > 0;
    }

    /** Returns the engine's initial distance along the route. */
    public double getInitialPosition() {
        return initialPosition;
    }

    /**
         * Represents a distance scaled motion in the game.
         */
        private record DistanceScaledMotion(Motion motion, double scale) implements Motion {

            @Serial
            private static final long serialVersionUID = 1L;

        /**
         * Creates a distance scaled motion from the supplied values.
         *
         * @param motion the motion
         * @param scale  the scale
         */
        private DistanceScaledMotion {
        }

            /**
             * Returns the total time.
             *
             * @return the total time
             */
            @Override
            public double getTotalTime() {
                return motion.getTotalTime();
            }

            /**
             * Returns the total distance.
             *
             * @return the total distance
             */
            @Override
            public double getTotalDistance() {
                return motion.getTotalDistance() * scale;
            }

            /**
             * Returns the distance at time.
             *
             * @param time the time
             * @return the distance at time
             */
            @Override
            public double calculateDistanceAtTime(double time) {
                return motion.calculateDistanceAtTime(time) * scale;
            }

            /**
             * Returns the time at distance.
             *
             * @param distance the distance
             * @return the time at distance
             */
            @Override
            public double calculateTimeAtDistance(double distance) {
                return motion.calculateTimeAtDistance(distance / scale);
            }

            /**
             * Returns the speed at time.
             *
             * @param time the time
             * @return the speed at time
             */
            @Override
            public double calculateSpeedAtTime(double time) {
                return motion.calculateSpeedAtTime(time) * scale;
            }

            /**
             * Returns the acceleration at time.
             *
             * @param time the time
             * @return the acceleration at time
             */
            @Override
            public double calculateAccelerationAtTime(double time) {
                return motion.calculateAccelerationAtTime(time) * scale;
            }

            /**
             * Returns whether this object is equal to the specified object.
             *
             * @param obj the object to compare with this object
             * @return true if this object is equal to the specified object, otherwise false
             */
            @Override
            public boolean equals(Object obj) {
                if (this == obj) return true;
                if (!(obj instanceof DistanceScaledMotion(Motion motion1, double scale1))) return false;
                return Double.compare(scale, scale1) == 0 && motion.equals(motion1);
            }

            /**
             * Returns a hash code for this object.
             *
             * @return the hash code for this object
             */
            @Override
            public int hashCode() {
                return 31 * motion.hashCode() + Double.hashCode(scale);
            }
        }


    /**
     * Creates the motion of a train that stops where this motion ends and waits there, for
     * example for the track ahead to clear.
     *
     * @return the stopped motion
     */
    public TrainMotion stopAtEnd() {
        PathOnTiles tiles = getTiles(getDuration());
        return new TrainMotion(tiles, tiles.steps(), getTrainLength(), ConstantAccelerationMotion.STOPPED);
    }

    /**
     * Creates the motion of a train that continues from where this motion ends by one more step.
     *
     * @param step the tile transition to take next
     * @param speeds the speeds along the step
     * @return the next motion
     */
    public TrainMotion continueWith(TileTransition step, Motion speeds) {
        PathOnTiles currentTiles = getTiles(getDuration());
        return new TrainMotion(currentTiles.addStep(step), currentTiles.steps(), getTrainLength(), speeds);
    }
}
