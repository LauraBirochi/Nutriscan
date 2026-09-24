package br.edu.scanner;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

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
}
