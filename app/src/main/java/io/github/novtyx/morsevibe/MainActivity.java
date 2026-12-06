package io.github.novtyx.morsevibe;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private TextInputEditText textInput;
    private TextInputEditText delimiterInput;
    private TextView previewView;
    private TextView serviceStatusView;
    private TextView speedLabelView;
    private Slider speedSlider;
    private TextView lineDelayLabelView;
    private Slider lineDelaySlider;
    private MaterialButton openSessionButton;
    private MaterialButtonToggleGroup modeToggle;
    private MaterialSwitch volumeFallbackSwitch;
    private MaterialSwitch blackoutSwitch;
    private MaterialSwitch keepAliveSwitch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        textInput = findViewById(R.id.etText);
        delimiterInput = findViewById(R.id.etDelimiter);
        previewView = findViewById(R.id.tvPreview);
        serviceStatusView = findViewById(R.id.tvServiceStatus);
        speedLabelView = findViewById(R.id.tvSpeedLabel);
        speedSlider = findViewById(R.id.sliderSpeed);
        lineDelayLabelView = findViewById(R.id.tvLineDelayLabel);
        lineDelaySlider = findViewById(R.id.sliderLineDelay);
        openSessionButton = findViewById(R.id.btnOpenSession);
        modeToggle = findViewById(R.id.toggleMode);
        volumeFallbackSwitch = findViewById(R.id.switchVolumeFallback);
        blackoutSwitch = findViewById(R.id.switchBlackout);
        keepAliveSwitch = findViewById(R.id.switchKeepAlive);

        SessionState state = SessionState.get(this);
        textInput.setText(state.getDraftText());
        delimiterInput.setText(state.getDelimiter());
        int storedUnit = state.getUnitMs();
        speedSlider.setValue(storedUnit);
        speedLabelView.setText(getString(R.string.speed_label, storedUnit));

        int storedDelay = Math.max(0, Math.min(2000,
                (state.getLineDelayMs() / 50) * 50));
        lineDelaySlider.setValue(storedDelay);
        lineDelayLabelView.setText(getString(R.string.line_delay_label, storedDelay));
        modeToggle.check(modeButtonId(state.getHapticMode()));
        volumeFallbackSwitch.setChecked(state.isScreenOffFallbackEnabled());
        volumeFallbackSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            SessionState.get(this).setScreenOffFallbackEnabled(checked);
            VolumeKeyFallback.get(this).setEnabled(checked);
        });
        VolumeKeyFallback.get(this).setEnabled(state.isScreenOffFallbackEnabled());

        blackoutSwitch.setChecked(state.isBlackoutEnabled());
        blackoutSwitch.setOnCheckedChangeListener((buttonView, checked) ->
                SessionState.get(this).setBlackoutEnabled(checked));

        keepAliveSwitch.setChecked(state.isKeepAliveEnabled());
        keepAliveSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            SessionState current = SessionState.get(this);
            current.setKeepAliveEnabled(checked);
            if (checked) {
                requestNotificationPermission();
                if (current.isActive()) {
                    SessionKeepAliveService.start(this);
                }
            } else {
                SessionKeepAliveService.stop(this);
            }
        });

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updatePreview();
            }
        };
        textInput.addTextChangedListener(watcher);
        delimiterInput.addTextChangedListener(watcher);

        speedSlider.addOnChangeListener((slider, value, fromUser) -> {
            int unit = (int) value;
            speedLabelView.setText(getString(R.string.speed_label, unit));
            SessionState.get(this).setUnitMs(unit);
        });

        lineDelaySlider.addOnChangeListener((slider, value, fromUser) -> {
            int delay = (int) value;
            lineDelayLabelView.setText(getString(R.string.line_delay_label, delay));
            SessionState.get(this).setLineDelayMs(delay);
        });

        modeToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            String mode = checkedId == R.id.btnModeTap
                    ? SessionState.MODE_TAP
                    : checkedId == R.id.btnModeTts
                    ? SessionState.MODE_TTS
                    : SessionState.MODE_BUZZ;
            SessionState.get(this).setHapticMode(mode);
            if (SessionState.MODE_TTS.equals(mode)) {
                MorsePlayer.cancel();
            } else {
                TtsPlayer.stop();
            }
        });

        findViewById(R.id.btnEnableService).setOnClickListener(v -> openAccessibilitySettings());
        findViewById(R.id.btnBattery).setOnClickListener(v -> requestIgnoreBatteryOptimizations());
        findViewById(R.id.btnTest).setOnClickListener(v -> {
            int unit = (int) speedSlider.getValue();
            SessionState session = SessionState.get(this);
            session.setUnitMs(unit);
            String mode = session.getHapticMode();
            if (SessionState.MODE_TTS.equals(mode)) {
                TtsPlayer.speak(this, "СОС");
            } else {
                MorsePlayer.playCheck(this, unit, SessionState.MODE_TAP.equals(mode));
            }
        });
        findViewById(R.id.btnEffectSettings).setOnClickListener(v ->
                startActivity(new Intent(this, HapticSettingsActivity.class)));
        findViewById(R.id.btnStart).setOnClickListener(v -> startSession());
        openSessionButton.setOnClickListener(v ->
                startActivity(new Intent(this, SessionActivity.class)));

        updatePreview();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateServiceStatus();
        updateSessionButton();
        SessionState state = SessionState.get(this);
        if (state.isActive() && state.isKeepAliveEnabled()) {
            SessionKeepAliveService.start(this);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        SessionState state = SessionState.get(this);
        state.setDraftText(textInput.getText() == null ? "" : textInput.getText().toString());
        state.setDelimiter(delimiterInput.getText() == null
                ? "" : delimiterInput.getText().toString());
    }

    private void updatePreview() {
        String text = textInput.getText() == null ? "" : textInput.getText().toString();
        String delimiter = delimiterInput.getText() == null
                ? "" : delimiterInput.getText().toString();
        List<String> lines = TextSplitter.split(text, delimiter);
        if (lines.isEmpty()) {
            previewView.setText(R.string.preview_empty);
            return;
        }
        int shown = Math.min(lines.size(), 100);
        StringBuilder preview = new StringBuilder();
        for (int i = 0; i < shown; i++) {
            preview.append(i + 1).append(". ").append(lines.get(i)).append('\n');
        }
        if (lines.size() > shown) {
            preview.append(getString(R.string.preview_more, lines.size() - shown));
        } else {
            preview.setLength(preview.length() - 1);
        }
        previewView.setText(preview.toString());
    }

    private void startSession() {
        String text = textInput.getText() == null ? "" : textInput.getText().toString();
        String delimiter = delimiterInput.getText() == null
                ? "" : delimiterInput.getText().toString();
        int unit = (int) speedSlider.getValue();

        List<String> lines = TextSplitter.split(text, delimiter);
        if (lines.isEmpty()) {
            Toast.makeText(this, R.string.toast_text_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        SessionState state = SessionState.get(this);
        String mode = state.getHapticMode();
        if (!SessionState.MODE_TTS.equals(mode) && !MorsePlayer.hasVibrator(this)) {
            Toast.makeText(this, R.string.toast_no_vibrator, Toast.LENGTH_LONG).show();
            return;
        }
        if (!isAccessibilityServiceEnabled()) {
            Toast.makeText(this, R.string.toast_enable_service, Toast.LENGTH_LONG).show();
            openAccessibilitySettings();
            return;
        }

        state.setDraftText(text);
        state.setDelimiter(delimiter);
        state.setUnitMs(unit);

        SessionController.start(this, text, delimiter, unit);
        if (state.isKeepAliveEnabled()) {
            SessionKeepAliveService.start(this);
        }
        startActivity(new Intent(this, SessionActivity.class));
    }

    private void updateSessionButton() {
        SessionState state = SessionState.get(this);
        if (state.isActive()) {
            openSessionButton.setVisibility(View.VISIBLE);
            openSessionButton.setText(getString(R.string.btn_open_session,
                    state.getIndex() + 1, state.getLines().size()));
        } else {
            openSessionButton.setVisibility(View.GONE);
        }
    }

    private void updateServiceStatus() {
        boolean enabled = isAccessibilityServiceEnabled();
        serviceStatusView.setText(enabled
                ? R.string.service_status_on
                : R.string.service_status_off);
        serviceStatusView.setTextColor(getColor(
                enabled ? R.color.status_ok : R.color.status_bad));
    }

    private int modeButtonId(String mode) {
        if (SessionState.MODE_TAP.equals(mode)) {
            return R.id.btnModeTap;
        }
        if (SessionState.MODE_TTS.equals(mode)) {
            return R.id.btnModeTts;
        }
        return R.id.btnModeBuzz;
    }

    private boolean isAccessibilityServiceEnabled() {
        AccessibilityManager manager =
                (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        if (manager == null) {
            return false;
        }
        List<AccessibilityServiceInfo> services = manager
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo info : services) {
            ResolveInfo resolveInfo = info.getResolveInfo();
            if (resolveInfo == null || resolveInfo.serviceInfo == null) {
                continue;
            }
            if (getPackageName().equals(resolveInfo.serviceInfo.packageName)
                    && resolveInfo.serviceInfo.name.endsWith("MorseKeyService")) {
                return true;
            }
        }
        return false;
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, R.string.toast_enable_service, Toast.LENGTH_LONG).show();
        }
    }

    private void requestIgnoreBatteryOptimizations() {
        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        if (powerManager != null
                && powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
            Toast.makeText(this, R.string.toast_battery_ok, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        }
    }
}
