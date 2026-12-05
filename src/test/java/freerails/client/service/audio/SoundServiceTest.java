package freerails.client.service.audio;

import freerails.util.TestUtils;
import junit.framework.TestCase;

import java.io.IOException;

/**
 * Tests sound manager behavior.
 */
public class SoundServiceTest extends TestCase {

    /**
     * Tests loads and caches sound clip behavior.
     * @throws Exception if the test loads and caches sound clip operation fails.
     */
    public void testLoadsAndCachesSoundClip() throws Exception {
        SoundService manager = SoundService.getInstance();
        String sound = "/freerails/client/sounds/cash.wav";

        manager.addClip(sound);
        manager.addClip(sound);
    }

    /**
     * Tests missing sound resource is reported behavior.
     */
    public void testMissingSoundResourceIsReported() {
        TestUtils.assertThrows(IOException.class,
                () -> SoundService.getInstance().addClip("/missing-test-sound.wav"));
    }

    /**
     * Tests disabled sound playback does not load or play clip behavior.
     */
    public void testDisabledSoundPlaybackDoesNotLoadOrPlayClip() {
        SoundService manager = SoundService.getInstance();
        manager.setPlayingSounds(false);

        try {
            assertFalse(manager.isPlayingSounds());
            manager.playSound("/missing-test-sound.wav", 0);
            assertFalse(manager.isPlayingSounds());
        } finally {
            manager.setPlayingSounds(true);
        }

        assertTrue(manager.isPlayingSounds());
    }
}
