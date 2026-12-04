package tf.charles.droid.alarme.activities;

import android.app.Presentation;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;
import androidx.window.area.WindowAreaCapability;
import androidx.window.area.WindowAreaController;
import androidx.window.area.WindowAreaInfo;
import androidx.window.area.WindowAreaPresentationSessionCallback;
import androidx.window.area.WindowAreaSessionPresenter;
import androidx.window.core.ExperimentalWindowApi;
import androidx.window.java.area.WindowAreaControllerCallbackAdapter;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executor;

import tf.charles.droid.alarme.AlarmApp;
import tf.charles.droid.alarme.R;
import tf.charles.droid.alarme.alarms.AlarmInstance;
import tf.charles.droid.alarme.alarms.AlarmService;

/**
 * An example full-screen activity that shows and hides the system UI (i.e.
 * status bar and navigation/system bar) with user interaction.
 * @noinspection FieldMayBeFinal
 */
@ExperimentalWindowApi
public class AlarmActivity extends AppCompatActivity implements WindowAreaPresentationSessionCallback {
    public static Intent createLaunchIntent(Context context) {
        Intent alarmIntent = new Intent(context, AlarmActivity.class);
        alarmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK  | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        return alarmIntent;
    }

    private List<View> m_rootLayout = new ArrayList<>();
    private List<TextView> m_stopButton = new ArrayList<>();

    private Handler m_handler = null;

    private WindowAreaControllerCallbackAdapter windowAreaController = null;
    private Executor displayExecutor = null;
    private WindowAreaSessionPresenter rearScreenWindowAreaSession = null;
    private WindowAreaInfo rearScreenWindowAreaInfo = null;

    private AlarmInstance instance = null;

    private Presentation coverPresentation;
    private View coverRoot;
    private TextView coverStop;
    private View rearRoot;
    private TextView rearStop;
    private DisplayManager displayManager;
    private boolean activityResumed;
    private boolean closing;
    private boolean rearRequestPending;

    private boolean coverLaunchRequested;

    private final Consumer<List<WindowAreaInfo>> windowAreaListener = infos -> {
        rearScreenWindowAreaInfo = null;
        for (WindowAreaInfo info : infos) {
            if (info.getType().equals(WindowAreaInfo.Type.TYPE_REAR_FACING)) {
                rearScreenWindowAreaInfo = info;
                break;
            }
        }
        updateSecondaryDisplay();
    };

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { displayChanged(id); }
        @Override public void onDisplayChanged(int id) { displayChanged(id); }
        @Override public void onDisplayRemoved(int id) { displayChanged(id); }
    };

    private final Runnable renderAlarm = new Runnable() {
        @Override public void run() {
            if (closing || instance == null) {
                return;
            }
            if (!instance.isAlarmPlaying() || AlarmService.getCurrentAlarm() != instance) {
                closing = true;
                closeSecondaryWindows();
                finish();
                return;
            }
            if (instance.getDureeAube() > 0) {
                applySimulationAube();
            }
            // A paused inner-screen activity can still own the cover presentation.
            // Also observe alarm stop/replacement while that activity is paused.
            m_handler.postDelayed(this, 500);
        }
    };

    private void applySimulationAube() {
        final int[] couleurDebut = {254, 64, 0};
        final int[] couleurFin = {254, 254, 160};
        float fSol = instance.getAubeProgress();
        float brightness = fSol < 0.5f ? 0.01f
                : Math.min(0.01f + Math.min(0.495f, fSol - 0.5f) * 2, 1);
        applyBrightness(getWindow(), brightness);
        if (coverPresentation != null) {
            applyBrightness(coverPresentation.getWindow(), brightness);
        }
        if (rearScreenWindowAreaSession != null) {
            applyBrightness(rearScreenWindowAreaSession.getWindow(), brightness);
        }

        int[] couleur;
        if(fSol < 0.5) {
            couleur = new int[3];
            for(int i = 0 ; i < couleur.length ; i++)
                couleur[i] = (int) (((couleurFin[i] - couleurDebut[i]) * fSol * 2 + couleurDebut[i]) * fSol * 2);
        }
        else {
            couleur = couleurFin;
        }
        int bgColor = Color.rgb(couleur[0], couleur[1], couleur[2]);
        for(View v : m_rootLayout)
            v.setBackgroundColor(bgColor);

        int txtColor = (fSol < 0.2f) ? Color.WHITE : Color.BLACK;
        for(TextView tv : m_stopButton)
            tv.setTextColor(txtColor);
    }

    private void applyBrightness(Window window, float brightness) {
        if (window == null) {
            return;
        }
        try {
            WindowManager.LayoutParams attributes = window.getAttributes();
            if (attributes.screenBrightness != brightness) {
                attributes.screenBrightness = brightness;
                window.setAttributes(attributes);
            }
        } catch (RuntimeException e) {
            Log.w("AlarmPresentation", "Unable to set dawn brightness", e);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alarm);

        this.m_rootLayout.add(this.findViewById(R.id.root_layout));
        this.m_stopButton.add(this.findViewById(R.id.stop_button));
        instance = AlarmService.getCurrentAlarm();
        if (instance == null || !instance.isAlarmPlaying()) {
            finish();
            return;
        }
        m_handler = new Handler(getMainLooper());

        Window window = this.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            this.setTurnScreenOn(true);
            this.setShowWhenLocked(true);
        }

        getOnBackPressedDispatcher().addCallback(new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
            }
        });

        if (instance.getMoveStopButton() > 0) {
            if (this instanceof CoverAlarmActivity) {
                // This is the same ringing alarm; do not consume another click.
                randomizeStopButtonLocation(m_stopButton.get(0));
            } else {
                randomizeStopButtonLocation();
            }
        } else {
            centerStopButton();
        }
        displayManager = getSystemService(DisplayManager.class);
        if (displayManager != null) {
            displayManager.registerDisplayListener(displayListener, m_handler);
        }
        displayExecutor = ContextCompat.getMainExecutor(this);
        windowAreaController = new WindowAreaControllerCallbackAdapter(WindowAreaController.getOrCreate());
        windowAreaController.addWindowAreaInfoListListener(displayExecutor, windowAreaListener);
        updateSecondaryDisplay();
        m_handler.post(renderAlarm);

    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        AlarmInstance current = AlarmService.getCurrentAlarm();
        if (current != null && current.isAlarmPlaying() && current != instance) {
            instance = current;

            coverLaunchRequested = false;
            if (coverPresentation != null) {
                coverPresentation.setContentView(coverRoot);
            }
            if (instance.getMoveStopButton() > 0) {
                if (this instanceof CoverAlarmActivity) {
                    randomizeStopButtonLocation(m_stopButton.get(0));
                } else {
                    randomizeStopButtonLocation();
                }
            } else {
                centerStopButton();
            }
            updateSecondaryDisplay();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        updateSecondaryDisplay();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        AlarmApp.getInstance().updateAlarm();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Presentation policy can require a focused task on the other display.
        // Re-evaluate once that focus is actually granted, after onResume.
        if (hasFocus) {
            updateSecondaryDisplay();
        }
    }

    private void displayChanged(int id) {
        if (closing || isDestroyed()) {
            return;
        }
        updateSecondaryDisplay();
    }

    private void updateSecondaryDisplay() {
        if (closing || isFinishing() || isDestroyed() || instance == null
                || !instance.isAlarmPlaying() || displayManager == null
                || this instanceof CoverAlarmActivity) {
            return;
        }
        Display cover = AlarmDisplay.findFlip5CoverDisplay(this);
        Display main = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
        boolean useCover = cover != null && main != null
                && main.getState() != Display.STATE_ON
                && cover.getDisplayId() != getWindowManager().getDefaultDisplay().getDisplayId();
        if (useCover && coverLaunchRequested) {
            return;
        }
        if (!useCover && coverPresentation != null) {
            coverPresentation.dismiss();
        }
        if (useCover && coverPresentation == null && rearScreenWindowAreaSession == null) {
            showCoverPresentation(cover);
        }
        // Presentation works independently of Jetpack's folded-state capability.
        // Avoid opening two windows on the same display or requesting an unavailable mode.
        if (coverPresentation == null && activityResumed && !rearRequestPending
                && rearScreenWindowAreaSession == null && rearScreenWindowAreaInfo != null
                && rearScreenWindowAreaInfo.getCapability(
                WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA).getStatus()
                .equals(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE)) {
            rearRequestPending = true;
            try {
                windowAreaController.presentContentOnWindowArea(rearScreenWindowAreaInfo.getToken(),
                        this, displayExecutor, this);
            } catch (RuntimeException e) {
                rearRequestPending = false;
                Log.w("AlarmActivity", "Jetpack presentation request failed", e);
            }
        }
    }

    private void showCoverPresentation(Display display) {
        Presentation candidate = null;
        View root = null;
        TextView stop = null;
        try {
            // Keep the Presentation-created window context and type. Overriding its
            // type is invalid on Android 12+; no overlays or hidden APIs are used.
            candidate = new Presentation(this, display, R.style.FullscreenTheme);
            candidate.setCancelable(false);
            root = LayoutInflater.from(candidate.getContext()).inflate(R.layout.activity_alarm, null);
            stop = root.findViewById(R.id.stop_button);
            stop.setOnClickListener(this::stopAlarm);
            if (instance.getMoveStopButton() > 0) {
                randomizeStopButtonLocation(stop);
            } else {
                centerStopButton(stop);
            }
            candidate.setContentView(root);
            Window window = candidate.getWindow();
            if (window != null) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
            }
            coverPresentation = candidate;
            coverRoot = root;
            coverStop = stop;
            m_rootLayout.add(root);
            m_stopButton.add(stop);
            Presentation shown = candidate;
            View shownRoot = root;
            TextView shownStop = stop;
            candidate.setOnDismissListener(dialog -> {
                m_rootLayout.remove(shownRoot);
                m_stopButton.remove(shownStop);
                if (coverPresentation == shown) {
                    coverPresentation = null;
                    coverRoot = null;
                    coverStop = null;
                }
            });
            if (instance.getDureeAube() > 0) {
                applySimulationAube();
            }
            candidate.show();
            if (window != null) {
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT);
            }

        } catch (RuntimeException e) {
            m_rootLayout.remove(root);
            m_stopButton.remove(stop);
            if (coverPresentation == candidate) {
                coverPresentation = null;
                coverRoot = null;
                coverStop = null;
            }
            if (candidate != null) {
                candidate.dismiss();
            }
            if (e instanceof WindowManager.InvalidDisplayException) {
                tryLaunchCoverActivity(display);
            } else {
                Log.w("AlarmPresentation", "Unable to show cover presentation", e);
            }
        }
    }

    private void tryLaunchCoverActivity(Display display) {
        // Only hand off after the full-screen alarm activity has resumed, while
        // the inner panel is off and the Flip5's cover is actually awake.
        if (!activityResumed || coverLaunchRequested || closing
                || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                || display.getState() != Display.STATE_ON) {
            return;
        }
        Display main = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
        if (main == null || main.getState() != Display.STATE_OFF) {
            return;
        }
        if (!getPackageManager().hasSystemFeature(
                PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)) {
            return;
        }
        Intent intent = new Intent(this, CoverAlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        try {
            ActivityManager manager = getSystemService(ActivityManager.class);
            boolean allowed = manager != null && manager.isActivityStartAllowedOnDisplay(
                    this, display.getDisplayId(), intent);
            if (!allowed) {
                return;
            }
            // One attempt per alarm, no loops and no window-type/permission overrides.
            coverLaunchRequested = true;
            ActivityOptions options = ActivityOptions.makeBasic()
                    .setLaunchDisplayId(display.getDisplayId());
            startActivity(intent, options.toBundle());
        } catch (RuntimeException error) {
            Log.w("AlarmCoverActivity", "Direct cover activity launch failed", error);
        }
    }

    @Override
    public void onSessionStarted(@NonNull WindowAreaSessionPresenter session) {
        rearRequestPending = false;
        if (closing || isDestroyed() || coverPresentation != null
                || instance == null || !instance.isAlarmPlaying()) {
            session.close();
            return;
        }
        rearScreenWindowAreaSession = session;
        rearRoot = LayoutInflater.from(session.getContext()).inflate(R.layout.activity_alarm, null);
        rearStop = rearRoot.findViewById(R.id.stop_button);
        rearStop.setOnClickListener(this::stopAlarm);
        if (instance.getMoveStopButton() > 0) {
            randomizeStopButtonLocation(rearStop);
        } else {
            centerStopButton(rearStop);
        }
        m_rootLayout.add(rearRoot);
        m_stopButton.add(rearStop);
        session.setContentView(rearRoot);
        session.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (instance.getDureeAube() > 0) {
            applySimulationAube();
        }
    }

    @Override
    public void onSessionEnded(@Nullable Throwable error) {
        rearRequestPending = false;
        m_rootLayout.remove(rearRoot);
        m_stopButton.remove(rearStop);
        rearRoot = null;
        rearStop = null;
        rearScreenWindowAreaSession = null;
        if (error != null) {
            Log.w("AlarmActivity", "Rear display session failed", error);
        }
    }

    @Override
    public void onContainerVisibilityChanged(boolean isVisible) {
    }

    private void closeSecondaryWindows() {
        if (coverPresentation != null) {
            coverPresentation.dismiss();
        }
        if (rearScreenWindowAreaSession != null) {
            try {
                rearScreenWindowAreaSession.close();
            } catch (RuntimeException e) {
                Log.w("AlarmActivity", "Unable to close rear session", e);
            }
            rearScreenWindowAreaSession = null;
        }
    }

    @Override
    protected void onDestroy() {
        closing = true;
        if (m_handler != null) {
            m_handler.removeCallbacksAndMessages(null);
        }
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(displayListener);
        }
        if (windowAreaController != null) {
            windowAreaController.removeWindowAreaInfoListListener(windowAreaListener);
        }
        closeSecondaryWindows();
        super.onDestroy();
    }

    public void randomizeStopButtonLocation() {
        instance.decrementMoveStopBtn();
        for(TextView stopButton : m_stopButton)
            randomizeStopButtonLocation(stopButton);
    }

    public void randomizeStopButtonLocation(View btn) {
        int padding = (btn.getPaddingTop() + btn.getPaddingLeft() + btn.getPaddingBottom() + btn.getPaddingRight()) / 4;
        RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams)btn.getLayoutParams();
        for(int r = 0 ; r < params.getRules().length ; r++)
            params.removeRule(r);

        int paddingLeft;
        int paddingRight;

        double rH = Math.random();
        if(rH < 0.333) {
            params.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
            paddingLeft = 0;
            paddingRight = padding*2;
        }
        else if(rH < 0.667) {
            params.addRule(RelativeLayout.CENTER_HORIZONTAL);
            paddingLeft = padding;
            paddingRight = padding;
        }
        else {
            params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
            paddingLeft = padding*2;
            paddingRight = 0;
        }

        int paddingTop;
        int paddingBottom;
        double rV = Math.random();
        if(rV < 0.333) {
            params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            paddingTop = 0;
            paddingBottom = padding*2;
        }
        else if(rV < 0.667) {
            params.addRule(RelativeLayout.CENTER_VERTICAL);
            paddingTop = padding;
            paddingBottom = padding;
        }
        else {
            params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            paddingTop = padding*2;
            paddingBottom = 0;
        }

        btn.setLayoutParams(params);
        btn.setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom);
    }

    public void centerStopButton() {
        for(TextView stopButton : m_stopButton)
            centerStopButton(stopButton);
    }

    public void centerStopButton(View btn) {
        RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams)btn.getLayoutParams();
        for(int r = 0 ; r < params.getRules().length ; r++)
            params.removeRule(r);
        params.addRule(RelativeLayout.CENTER_IN_PARENT);
        btn.setLayoutParams(params);
    }

    public void stopAlarm(View v) {
        if(instance.getMoveStopButton() > 0) {
            randomizeStopButtonLocation();
            return;
        }

        if(instance.getMathematics() > 0) {
            askMath(v);
            return;
        }

        try {
            Intent service = new Intent(this, AlarmService.class);
            service.putExtra(AlarmApp.ALARM_ID, instance.getAlarme().getId());
            service.setAction(AlarmService.STOP_ALARM_ACTION);
            startService(service);
        }
        catch (Throwable t) {
            Log.e("Alarm", "Impossible d'arreter l'alarme par le service", t);
            instance.stop();
        }

        closing = true;
        m_handler.removeCallbacksAndMessages(null);
        closeSecondaryWindows();

        if(instance.getAlarme().getId() != Long.MIN_VALUE)
            finishAffinity();
        else
            finish();
    }

    private void askMath(View source) {
        // 1. Générer une opération aléatoire
        Random random = new Random();
        int operand1; // Nombre entre 0 et 9
        int operand2; // Nombre entre 0 et 9

        String operator;
        int correctAnswer;
        do {
            operand1 = random.nextInt(10); // Nombre entre 0 et 9
            operand2 = random.nextInt(10); // Nombre entre 0 et 9
            switch (random.nextInt(4)) { // +, -, *, /
                case 0:
                    operator = "+";
                    break;
                case 1:
                    operator = "-";
                    break;
                case 2:
                    operator = "×";
                    break;
                default:
                    operator = "÷";
                    if (operand2 == 0)
                        operand2++;
                    break;
            }

            // 2. Calculer la réponse correcte
            switch (operator) {
                case "+":
                    correctAnswer = operand1 + operand2;
                    break;
                case "-":
                    correctAnswer = operand1 - operand2;
                    break;
                case "×":
                    correctAnswer = operand1 * operand2;
                    break;
                case "÷":
                    correctAnswer = operand1 / operand2;
                    break;
                default:
                    correctAnswer = -1;
                    break;
            }
        }
        while (correctAnswer < 0);

        // 3. Créer la boîte de dialogue
        LayoutInflater inflater = LayoutInflater.from(source == coverStop && coverPresentation != null
                ? coverPresentation.getContext() : this);
        View dialogView = inflater.inflate(R.layout.dialog_math_input, null);

        EditText editTextAnswer = dialogView.findViewById(R.id.editTextAnswer);
        TextView textViewQuestion = dialogView.findViewById(R.id.textViewQuestion);

        textViewQuestion.setText(String.format("%d %s %d = ?", operand1, operator, operand2));

        int finalCorrectAnswer = correctAnswer;
        Runnable submitAnswer = () -> {
            int userAnswer;
            try {
                userAnswer = Integer.parseInt(editTextAnswer.getText().toString());
            } catch (NumberFormatException e) {
                userAnswer = -1;
            }
            if (userAnswer == finalCorrectAnswer) {
                instance.decrementMathematics();
            } else {
                Toast.makeText(this, R.string.dlg_maths_faux, Toast.LENGTH_LONG).show();
            }
            if (source == coverStop && coverPresentation != null) {
                coverPresentation.setContentView(coverRoot);
            }
            stopAlarm(source);
        };
        if (source == coverStop && coverPresentation != null) {
            // Keep the question in the existing cover window, rather than opening
            // a new dialog/IME window on the inner display with the Activity context.
            LinearLayout panel = new LinearLayout(coverPresentation.getContext());
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackgroundColor(Color.rgb(254, 254, 160));
            panel.addView(dialogView);
            Button submit = new Button(coverPresentation.getContext());
            submit.setText(R.string.dlg_maths_btn_ok);
            submit.setOnClickListener(button -> submitAnswer.run());
            panel.addView(submit);
            coverPresentation.setContentView(panel);
            editTextAnswer.requestFocus();
        } else {
            new MaterialAlertDialogBuilder(this, R.style.MaterialAlertDialog)
                    .setTitle(R.string.dlg_maths_title).setView(dialogView)
                    .setPositiveButton(R.string.dlg_maths_btn_ok, (dialog, which) -> submitAnswer.run())
                    .show();
        }
    }
}
