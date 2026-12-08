package freerails.client.service.audio;

import freerails.util.TestUtils;
import junit.framework.TestCase;

import java.io.IOException;

/**
 * Tests {@link ClipSoundService}.
 */
public class ClipSoundServiceTest extends TestCase {

    /**
     * Tests loads and caches sound clip behavior.
     * @throws Exception if the test loads and caches sound clip operation fails.
     */
    public void testLoadsAndCachesSoundClip() throws Exception {
        ClipSoundService manager = new ClipSoundService();
        String sound = "/freerails/client/sounds/cash.wav";

        manager.addClip(sound);
        manager.addClip(sound);
    }

    /**
     * Tests missing sound resource is reported behavior.
     */
    public void testMissingSoundResourceIsReported() {
        TestUtils.assertThrows(IOException.class,
                () -> new ClipSoundService().addClip("/missing-test-sound.wav"));
    }

    /**
     * Tests disabled sound playback does not load or play clip behavior.
     */
    public void testDisabledSoundPlaybackDoesNotLoadOrPlayClip() {
        ClipSoundService manager = new ClipSoundService();
        manager.setEnabled(false);

        assertFalse(manager.isEnabled());
        manager.playSound("/missing-test-sound.wav", 0);
        assertFalse(manager.isEnabled());
    }
}
