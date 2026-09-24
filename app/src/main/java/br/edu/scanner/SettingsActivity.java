package br.edu.scanner;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.materialswitch.MaterialSwitch;

public class SettingsActivity extends BaseActivity {

    private ImageView buttonBack;
    private MaterialSwitch switchDarkMode;
    private MaterialSwitch switchVibrate;
    private MaterialSwitch switchHistory;
    private MaterialSwitch switchExpirationNotification;

    private Button buttonFontDecrease;
    private Button buttonFontIncrease;
    private TextView textFontSizeLabel;
    private TextView textFontSizePreview;

    private int currentFontIndex;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);

        // Obter escala de fonte persistida
        currentFontIndex = FontScaleHelper.getFontScaleIndex(this);

        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            int initialPaddingLeft = mainView.getPaddingLeft();
            int initialPaddingTop = mainView.getPaddingTop();
            int initialPaddingRight = mainView.getPaddingRight();
            int initialPaddingBottom = mainView.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(
                        initialPaddingLeft + systemBars.left,
                        initialPaddingTop + systemBars.top,
                        initialPaddingRight + systemBars.right,
                        initialPaddingBottom + systemBars.bottom
                );
                return insets;
            });
        }

        // Binding das Views
        buttonBack = findViewById(R.id.buttonBack);
        switchDarkMode = findViewById(R.id.switchDarkMode);
        switchVibrate = findViewById(R.id.switchVibrate);
        switchHistory = findViewById(R.id.switchHistory);
        switchExpirationNotification = findViewById(R.id.switchExpirationNotification);

        buttonFontDecrease = findViewById(R.id.buttonFontDecrease);
        buttonFontIncrease = findViewById(R.id.buttonFontIncrease);
        textFontSizeLabel = findViewById(R.id.textFontSizeLabel);
        textFontSizePreview = findViewById(R.id.textFontSizePreview);

        // Ação Voltar
        if (buttonBack != null) {
            buttonBack.setOnClickListener(v -> finish());
        }

        // Configuração dos controles de fonte
        setupFontControls();

        // Configuração dos switches com persistência e feedback
        setupSwitches();
    }

    private void setupFontControls() {
        updateFontDisplay();

        if (buttonFontDecrease != null) {
            buttonFontDecrease.setOnClickListener(v -> {
                if (currentFontIndex > 0) {
                    currentFontIndex--;
                    applyFontChange();
                } else {
                    Toast.makeText(this, getString(R.string.font_size_min), Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (buttonFontIncrease != null) {
            buttonFontIncrease.setOnClickListener(v -> {
                if (currentFontIndex < FontScaleHelper.FONT_SCALES.length - 1) {
                    currentFontIndex++;
                    applyFontChange();
                } else {
                    Toast.makeText(this, getString(R.string.font_size_max), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void applyFontChange() {
        FontScaleHelper.setFontScaleIndex(this, currentFontIndex);
        updateFontDisplay();
        Toast.makeText(this, getString(R.string.font_size_label, FontScaleHelper.FONT_LABELS[currentFontIndex]), Toast.LENGTH_SHORT).show();
    }

    private void updateFontDisplay() {
        if (textFontSizeLabel != null) {
            textFontSizeLabel.setText(FontScaleHelper.FONT_LABELS[currentFontIndex]);
        }
        if (textFontSizePreview != null) {
            float baseSizeSp = 14f;
            float scaledSizeSp = baseSizeSp * FontScaleHelper.FONT_SCALES[currentFontIndex];
            textFontSizePreview.setTextSize(scaledSizeSp);
        }
    }

    private void setupSwitches() {
        // Inicializa o switch de modo escuro com a preferência salva
        if (switchDarkMode != null) {
            switchDarkMode.setChecked(ThemeHelper.isDarkMode(this));
            switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked != ThemeHelper.isDarkMode(this)) {
                    ThemeHelper.setDarkMode(this, isChecked);
                    ThemeHelper.applyTheme(this);
                    String msg = isChecked ? getString(R.string.theme_dark_on) : getString(R.string.theme_dark_off);
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (switchVibrate != null) {
            switchVibrate.setOnCheckedChangeListener((buttonView, isChecked) -> {
                String msg = isChecked ? getString(R.string.vibration_on) : getString(R.string.vibration_off);
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            });
        }

        if (switchHistory != null) {
            switchHistory.setOnCheckedChangeListener((buttonView, isChecked) -> {
                String msg = isChecked ? getString(R.string.history_save_on) : getString(R.string.history_save_off);
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            });
        }

        if (switchExpirationNotification != null) {
            switchExpirationNotification.setOnCheckedChangeListener((buttonView, isChecked) -> {
                String msg = isChecked ? getString(R.string.expiration_alert_on) : getString(R.string.expiration_alert_off);
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            });
        }
    }
}
