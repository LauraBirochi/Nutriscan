package br.edu.scanner;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public abstract class BaseActivity extends AppCompatActivity {

    private int activeFontScaleIndex = -1;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(FontScaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        // Aplica a preferência de tema antes do inflamento da view
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        activeFontScaleIndex = FontScaleHelper.getFontScaleIndex(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        int currentIndex = FontScaleHelper.getFontScaleIndex(this);
        // Se a escala de fonte mudou nas configurações, recria a Activity para aplicar a nova escala em todas as views
        if (activeFontScaleIndex != -1 && activeFontScaleIndex != currentIndex) {
            activeFontScaleIndex = currentIndex;
            recreate();
        }
    }

    /**
     * Preserva o padding original de {@code targetView} e aplica os insets das barras do sistema
     * e recorte de tela ({@code displayCutout}).
     */
    protected void applySystemBarsPadding(@Nullable View targetView, boolean includeBottomInsets) {
        if (targetView == null) {
            return;
        }
        final int initialPaddingLeft = targetView.getPaddingLeft();
        final int initialPaddingTop = targetView.getPaddingTop();
        final int initialPaddingRight = targetView.getPaddingRight();
        final int initialPaddingBottom = targetView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(targetView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initialPaddingLeft + insets.left,
                    initialPaddingTop + insets.top,
                    initialPaddingRight + insets.right,
                    includeBottomInsets ? initialPaddingBottom + insets.bottom : initialPaddingBottom
            );
            return windowInsets;
        });
    }
}
