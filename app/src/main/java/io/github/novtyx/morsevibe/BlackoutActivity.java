package io.github.novtyx.morsevibe;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Чёрный экран на минимальной яркости.
 *
 * Нужен для MIUI/HyperOS: когда дисплей выключен, прошивка не отдаёт
 * кнопки громкости accessibility-службе. Здесь дисплей формально включён
 * (и не гаснет), поэтому управление работает, а визуально экран чёрный.
 *
 * Выход — остановка сессии одновременным Vol+ и Vol−.
 */
public class BlackoutActivity extends AppCompatActivity implements SessionState.Listener {

    private SessionState state;
    private boolean listening = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = 0.0f;
        getWindow().setAttributes(params);

        View black = new View(this);
        black.setBackgroundColor(Color.BLACK);
        black.setClickable(true);
        // Касания не должны ничего делать: выйти можно только блокировкой
        // экрана кнопкой питания (или остановкой сессии Vol+ и Vol−).
        black.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                v.performClick();
            }
            return true;
        });
        setContentView(black);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Блокируем системный «назад», пока экран чёрный.
            }
        });

        state = SessionState.get(this);
        if (!state.isActive()) {
            finish();
            return;
        }
        state.addListener(this);
        listening = true;
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Экран погасили кнопкой питания (или ушли из приложения) —
        // закрываем шторку. Сессия и текущая строка остаются как были,
        // при возврате нужно снова нажать «Чёрный экран».
        if (!isChangingConfigurations()) {
            finish();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersive();
        }
    }

    @SuppressWarnings("deprecation") // immersive-флаги работают на всех API 30+
    private void applyImmersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onSessionChanged() {
        if (!state.isActive()) {
            finish();
        }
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
