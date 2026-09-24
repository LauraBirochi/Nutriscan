package br.edu.scanner;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends BaseActivity {

    private Button buttonScan;
    private Button buttonHistory;
    private ImageView iconMenu;
    private ImageView iconSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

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
        buttonScan = findViewById(R.id.buttonScan);
        buttonHistory = findViewById(R.id.buttonHistory);
        iconMenu = findViewById(R.id.iconMenu);
        iconSettings = findViewById(R.id.iconSettings);

        // Ação do Botão NOVO ESCANEAMENTO -> Abre a tela de Scan
        if (buttonScan != null) {
            buttonScan.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, ScanActivity.class);
                startActivity(intent);
            });
        }

        // Ação do Botão HISTÓRICO
        if (buttonHistory != null) {
            buttonHistory.setOnClickListener(v ->
                    Toast.makeText(this, getString(R.string.history_opening), Toast.LENGTH_SHORT).show());
        }

        // Ação do Menu
        if (iconMenu != null) {
            iconMenu.setOnClickListener(v ->
                    Toast.makeText(this, getString(R.string.menu_triggered), Toast.LENGTH_SHORT).show());
        }

        // Ação de Configurações -> Abre a tela SettingsActivity
        if (iconSettings != null) {
            iconSettings.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            });
        }
    }
}