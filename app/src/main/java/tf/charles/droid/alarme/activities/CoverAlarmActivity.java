package tf.charles.droid.alarme.activities;

import androidx.window.core.ExperimentalWindowApi;

/**
 * Separate task/component for a direct Flex Window launch. Reusing the primary
 * singleInstance component can bring its existing inner-screen task forward.
 * The alarm controls and renderer are shared with AlarmActivity.
 */
@ExperimentalWindowApi
public class CoverAlarmActivity extends AlarmActivity {
}
