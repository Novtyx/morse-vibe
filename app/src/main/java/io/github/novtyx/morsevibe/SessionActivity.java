package io.github.novtyx.morsevibe;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class SessionActivity extends AppCompatActivity implements SessionState.Listener {

    private SessionState state;
    private TextView positionView;
    private TextView lineView;
    private TextView codeView;
    private View blackoutButton;
    private View blackoutHint;
    private boolean listening = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_session);

        state = SessionState.get(this);
        positionView = findViewById(R.id.tvPosition);
        lineView = findViewById(R.id.tvLine);
        codeView = findViewById(R.id.tvCode);
        blackoutButton = findViewById(R.id.btnBlackout);
        blackoutHint = findViewById(R.id.tvBlackoutHint);

        if (!state.isActive()) {
            finish();
            return;
        }

        state.addListener(this);
        listening = true;

        findViewById(R.id.btnPrev).setOnClickListener(v -> SessionController.prev(this));
        findViewById(R.id.btnNext).setOnClickListener(v -> SessionController.next(this));
        findViewById(R.id.btnReplay).setOnClickListener(v -> SessionController.replay(this));
        findViewById(R.id.btnBlackout).setOnClickListener(v ->
                startActivity(new Intent(this, BlackoutActivity.class)));
        findViewById(R.id.btnStop).setOnClickListener(v -> {
            SessionController.stop(this);
            finish();
        });

        render();
        updateBlackoutVisibility();
    }

    private void updateBlackoutVisibility() {
        int visibility = SessionState.get(this).isBlackoutEnabled()
                ? View.VISIBLE : View.GONE;
        blackoutButton.setVisibility(visibility);
        blackoutHint.setVisibility(visibility);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateBlackoutVisibility();
    }

    @Override
    public void onSessionChanged() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        render();
    }

    private void render() {
        if (!state.isActive()) {
            finish();
            return;
        }
        int index = state.getIndex();
        int total = state.getLines().size();
        positionView.setText(getString(R.string.session_position, index + 1, total));
        String line = state.getCurrentLine();
        lineView.setText(line);
        String code = MorseCodec.toMorse(line);
        codeView.setText(code.isEmpty() ? "" : code);
    }

    @Override
    protected void onDestroy() {
        if (listening) {
            state.removeListener(this);
            listening = false;
        }
        super.onDestroy();
    }
}
