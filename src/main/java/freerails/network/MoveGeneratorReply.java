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

package freerails.network;

import freerails.move.MoveStatus;

import java.io.Serial;
import java.io.Serializable;

/**
 * Records the success or failure of an attempt to execute a move.
 */
public class MoveGeneratorReply implements Serializable {

    public static final MoveGeneratorReply OK = new MoveGeneratorReply(MoveStatus.OK);
    @Serial
    private static final long serialVersionUID = 1L;
    public final MoveStatus status;

    /**
     * Creates a try move status from the supplied values.
     *
     * @param status the status
     */
    private MoveGeneratorReply(MoveStatus status) {
        this.status = status;
    }

    /**
     * @param reason the explanation for the failed move attempt
     * @return a failed move status containing the supplied reason
     */
    public static MoveGeneratorReply failed(String reason) {
        return new MoveGeneratorReply(MoveStatus.fail(reason));
    }

    /**
     * @param status the move status to convert to a serializable result
     * @return a serializable representation of the supplied move status
     */
    public static Serializable of(MoveStatus status) {
        if (status.isSuccess()) {
            return OK;
        }
        return new MoveGeneratorReply(status);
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
        if (!(obj instanceof MoveGeneratorReply reply)) return false;

        return status.equals(reply.status);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return status.hashCode();
    }

    /**
     * Avoid creating a duplicate when deserializing.
     */
    @Serial
    private Object readResolve() {
        if (status.isSuccess()) {
            return OK;
        }
        return this;
    }
}