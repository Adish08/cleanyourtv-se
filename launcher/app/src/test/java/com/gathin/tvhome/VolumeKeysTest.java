package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class VolumeKeysTest {
    // Android's values, written out: android.view.KeyEvent and AudioManager aren't available in JVM tests.
    private static final int KEYCODE_VOLUME_UP = 24;
    private static final int KEYCODE_VOLUME_DOWN = 25;
    private static final int KEYCODE_VOLUME_MUTE = 164;
    private static final int KEYCODE_DPAD_UP = 19;
    private static final int ADJUST_RAISE = 1;
    private static final int ADJUST_LOWER = -1;

    @Test
    public void volumeUpAndDownAreHandled() {
        assertEquals(ADJUST_RAISE, VolumeKeys.direction(KEYCODE_VOLUME_UP));
        assertEquals(ADJUST_LOWER, VolumeKeys.direction(KEYCODE_VOLUME_DOWN));
    }

    @Test
    public void otherKeysPassThrough() {
        // Mute and navigation keys are outside the volume repeat helper.
        assertEquals(0, VolumeKeys.direction(KEYCODE_VOLUME_MUTE));
        assertEquals(0, VolumeKeys.direction(KEYCODE_DPAD_UP));
    }

}
