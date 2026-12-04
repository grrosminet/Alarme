package tf.charles.droid.alarme.activities;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;

/** Identify the Samsung Flip5 cover panel without moving an activity. */
public final class AlarmDisplay {

    private AlarmDisplay() {
    }

    /** Samsung documents display 1 as the Flip5 Flex Window. Do not select cast displays. */
    public static Display findFlip5CoverDisplay(Context context) {
        if (!"samsung".equalsIgnoreCase(Build.MANUFACTURER) || !Build.MODEL.startsWith("SM-F731")) {
            return null;
        }
        DisplayManager manager = context.getSystemService(DisplayManager.class);
        Display display = manager == null ? null : manager.getDisplay(1);
        if (display == null || !display.isValid()) {
            return null;
        }
        Display.Mode mode = display.getMode();
        int width = mode.getPhysicalWidth();
        int height = mode.getPhysicalHeight();
        return (width == 720 && height == 748) || (width == 748 && height == 720) ? display : null;
    }

}
