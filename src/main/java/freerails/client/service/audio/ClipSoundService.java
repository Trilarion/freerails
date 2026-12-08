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

package freerails.client.service.audio;

import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import javax.sound.sampled.*;
import java.io.IOException;
import java.net.URL;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;

/**
 * Plays sounds with {@code javax.sound}. Samples are read
 * into a byte arrays so that they don't need to be loaded from disk each time
 * they are played.
 */
public final class ClipSoundService implements SoundService, LineListener {

    private static final TaggedLogger logger = Logger.tag("ClipSoundService");
    private final Map<String, AudioSample> samples = new HashMap<>();
    private final Deque<Clip> voices = new LinkedList<>();
    private int maxLines;
    private Mixer mixer;
    private volatile boolean enabled = true;
    private boolean closed;

    /**
     * Selects an audio mixer capable of playing the sound format, and loads the sounds of the
     * game, so that their first playback is not delayed.
     */
    public ClipSoundService() {
        AudioFormat format = new AudioFormat(8000.0f, 16, 1, true, false);
        DataLine.Info lineInfo = new DataLine.Info(Clip.class, format);
        for (Mixer.Info mo : AudioSystem.getMixerInfo()) {
            Mixer candidate = AudioSystem.getMixer(mo);
            int candidateMaxLines = candidate.getMaxLines(lineInfo);
            if (candidateMaxLines > 0) {
                mixer = candidate;
                maxLines = candidateMaxLines;
                if (maxLines >= 32) {
                    break;
                }
            }
        }
        preloadGameSounds();
    }

    /**
     * Loads and caches a sound resource for later playback.
     *
     * @param s classpath resource path of the sound
     * @throws IOException if the resource is missing, empty, or cannot be read
     * @throws UnsupportedAudioFileException if the resource format is unsupported
     */
    synchronized void addClip(String s) throws IOException, UnsupportedAudioFileException {
        if (samples.containsKey(s)) {
            return;
        }

        URL url = getClass().getResource(s);
        if (url == null) {
            throw new IOException("Sound resource not found: " + s);
        }
        try (AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(url)) {
            AudioFormat format = audioInputStream.getFormat();
            byte[] audio = audioInputStream.readAllBytes();
            if (audio.length == 0) {
                throw new IOException("Sound resource is empty: " + s);
            }
            samples.put(s, new AudioSample(format, audio,
                    new DataLine.Info(Clip.class, format, audio.length)));
        }
    }

    /**
     * Loads the sounds of the game, so that their first playback is not delayed. A sound that
     * cannot be loaded is logged and skipped; it is tried again when it is played.
     */
    private void preloadGameSounds() {
        for (Sound sound : Sound.values()) {
            try {
                addClip(sound.resource());
            } catch (IOException | UnsupportedAudioFileException e) {
                logger.warn(e, "Could not load sound " + sound.resource());
            }
        }
    }

    /**
     * Plays a sound of the game.
     *
     * @param sound the sound
     * @param loops number of repetitions as interpreted by {@link Clip#loop(int)}
     */
    @Override
    public void play(Sound sound, int loops) {
        playSound(sound.resource(), loops);
    }

    /**
     * Plays a sound, reusing an available audio line when necessary.
     *
     * @param s classpath resource path of the sound
     * @param loops number of repetitions as interpreted by {@link Clip#loop(int)}
     */
    synchronized void playSound(String s, int loops) {
        if (!enabled || closed) {
            return;
        }
        if (mixer == null || maxLines == 0) {
            logger.warn("No audio mixer is available; cannot play sound " + s);
            return;
        }
        try {
            addClip(s);
            AudioSample sample = samples.get(s);
            Clip clip;
            if (voices.size() < maxLines) {
                clip = (Clip) mixer.getLine(sample.info());
            } else {
                clip = voices.removeFirst();
                clip.stop();
                clip.flush();
                clip.close();
            }
            try {
                clip.addLineListener(this);
                clip.open(sample.format(), sample.audio(), 0, sample.audio().length);
                voices.addLast(clip);
                clip.loop(loops);
            } catch (LineUnavailableException | IllegalArgumentException e) {
                clip.close();
                throw e;
            }
        } catch (LineUnavailableException | IOException | UnsupportedAudioFileException
                 | IllegalArgumentException e) {
            logger.warn(e, "Could not play sound " + s);
        }
    }

    /**
     * Releases a clip after it reports that playback has stopped.
     *
     * @param event audio line event
     */
    @Override
    public synchronized void update(LineEvent event) {
        if (event.getType() == LineEvent.Type.STOP && event.getSource() instanceof Clip clip
                && voices.remove(clip)) {
            clip.close();
        }
    }

    /**
     * Indicates whether sound playback is enabled.
     *
     * @return {@code true} if sounds may be played
     */
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Stops the sounds that play and releases their lines; later sounds are not played.
     */
    @Override
    public synchronized void close() {
        closed = true;
        for (Clip clip : voices) {
            clip.close();
        }
        voices.clear();
    }

    /**
     * Stores the audio data and properties of a sample.
     *
     * @param format format used to decode and play the sample
     * @param audio encoded audio bytes
     * @param info audio-line metadata for the sample
     */
    private record AudioSample(AudioFormat format, byte[] audio, DataLine.Info info) {
    }

}