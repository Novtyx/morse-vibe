package io.github.novtyx.morsevibe;

import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

/** Назначение haptic-эффектов на элементы морзе. */
public class HapticSettingsActivity extends AppCompatActivity {

    private interface EffectSetter {
        void set(int effectIndex);
    }

    private static final class Row {
        final Spinner spinner;
        final int defaultIndex;

        Row(Spinner spinner, int defaultIndex) {
            this.spinner = spinner;
            this.defaultIndex = defaultIndex;
        }
    }

    private final List<Row> rows = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_haptic_settings);

        LinearLayout container = findViewById(R.id.rowsContainer);
        SessionState state = SessionState.get(this);
        String[] labels = HapticEffects.labels(this);

        addRow(container, R.string.haptic_row_dot, labels,
                state.getDotEffectIndex(), HapticEffects.DEFAULT_DOT,
                state::setDotEffectIndex);
        addRow(container, R.string.haptic_row_dash, labels,
                state.getDashEffectIndex(), HapticEffects.DEFAULT_DASH,
                state::setDashEffectIndex);
        addRow(container, R.string.haptic_row_boundary, labels,
                state.getBoundaryEffectIndex(), HapticEffects.DEFAULT_BOUNDARY,
                state::setBoundaryEffectIndex);
        addRow(container, R.string.haptic_row_stop, labels,
                state.getStopEffectIndex(), HapticEffects.DEFAULT_STOP,
                state::setStopEffectIndex);

        findViewById(R.id.btnResetEffects).setOnClickListener(v -> resetEffects());
    }

    private void addRow(LinearLayout container, int labelRes, String[] labels,
                        int currentIndex, int defaultIndex, EffectSetter setter) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, dp(8), 0, dp(8));

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(16);
        block.addView(label);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);

        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(currentIndex);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view,
                                       int position, long id) {
                setter.set(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        controls.addView(spinner, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton preview = new ImageButton(this);
        preview.setImageResource(android.R.drawable.ic_media_play);
        preview.setColorFilter(resolveThemeColor(android.R.attr.colorControlNormal));
        preview.setContentDescription(getString(R.string.preview_effect));
        TypedValue background = new TypedValue();
        getTheme().resolveAttribute(
                android.R.attr.selectableItemBackgroundBorderless, background, true);
        if (background.resourceId != 0) {
            preview.setBackgroundResource(background.resourceId);
        } else {
            preview.setBackgroundColor(Color.TRANSPARENT);
        }
        preview.setPadding(dp(8), dp(8), dp(8), dp(8));
        preview.setOnClickListener(v -> MorsePlayer.playEffect(this,
                spinner.getSelectedItemPosition()));
        controls.addView(preview, new LinearLayout.LayoutParams(dp(44), dp(44)));

        block.addView(controls);
        rows.add(new Row(spinner, defaultIndex));
        container.addView(block);
    }

    private int resolveThemeColor(int attr) {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attr, value, true);
        if (value.resourceId != 0) {
            return getColor(value.resourceId);
        }
        return Color.WHITE;
    }

    private void resetEffects() {
        SessionState state = SessionState.get(this);
        state.setDotEffectIndex(HapticEffects.DEFAULT_DOT);
        state.setDashEffectIndex(HapticEffects.DEFAULT_DASH);
        state.setBoundaryEffectIndex(HapticEffects.DEFAULT_BOUNDARY);
        state.setStopEffectIndex(HapticEffects.DEFAULT_STOP);
        for (Row row : rows) {
            row.spinner.setSelection(row.defaultIndex);
        }
        MorsePlayer.playEffect(this, HapticEffects.DEFAULT_DOT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
