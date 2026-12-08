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

package freerails.client.service.notification;

import freerails.client.service.audio.Sound;
import freerails.client.service.audio.SoundService;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Plays the sound of each game event that has one: a cash register for deliveries, a whistle for
 * departing trains, and the track sounds.
 */
public final class SoundEffects implements Consumer<GameEvent> {

    /** Revenue for each extra loop of the cash register sound. */
    static final long REVENUE_PER_CASH_SOUND_LOOP = 4000;

    private final SoundService soundService;

    /**
     * Creates the sound effects.
     *
     * @param soundService plays the sounds
     */
    public SoundEffects(SoundService soundService) {
        this.soundService = Objects.requireNonNull(soundService, "soundService");
    }

    /**
     * Plays the sound of an event.
     *
     * @param event the event
     */
    @Override
    public void accept(GameEvent event) {
        switch (event) {
            case GameEvent.DeliveryEvent delivery -> {
                // The greater the revenue, the more loops of the sample are played.
                long loops = delivery.revenue().amount() / REVENUE_PER_CASH_SOUND_LOOP;
                soundService.play(Sound.CASH, (int) Math.clamp(loops, 0, Integer.MAX_VALUE));
            }
            case GameEvent.TrainDepartedEvent ignored -> soundService.play(Sound.WHISTLE, 0);
            case GameEvent.TrackBuiltEvent ignored -> soundService.play(Sound.BUILD_TRACK, 0);
            case GameEvent.TrackRemovedEvent ignored -> soundService.play(Sound.REMOVE_TRACK, 0);
            case GameEvent.SpeedChangedEvent ignored -> {
                // no sound
            }
            case GameEvent.ServerMessageEvent ignored -> {
                // no sound
            }
            case GameEvent.MoveRejectedEvent ignored -> {
                // no sound
            }
        }
    }
}
