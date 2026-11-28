package br.edu.scanner;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import br.edu.scanner.presentation.history.HistoryActivity;

public class MainActivity extends BaseActivity {

    private Button buttonScan;
    private Button buttonHistory;
    private ImageView iconMenu;
    private ImageView iconSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Redireciona para o Onboarding apenas no primeiro acesso do usuário
        if (!PreferencesHelper.isOnboardingCompleted(this)) {
            startActivity(OnboardingActivity.newIntent(this, false));
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        applySystemBarsPadding(findViewById(R.id.main), true);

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

        // Ação do Botão HISTÓRICO -> Abre a tela HistoryActivity
        if (buttonHistory != null) {
            buttonHistory.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, HistoryActivity.class);
                startActivity(intent);
            });
        }

        // Ação do Menu Principal (BottomSheet informativo e educativo)
        if (iconMenu != null) {
            iconMenu.setOnClickListener(v -> showMainMenu());
        }

        // Ação de Configurações -> Abre a tela SettingsActivity
        if (iconSettings != null) {
            iconSettings.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            });
        }
    }

    private void showMainMenu() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.layout_main_menu_bottom_sheet, null);
        dialog.setContentView(sheetView);

        // Ação Fechar Superior
        View btnClose = sheetView.findViewById(R.id.btnCloseMenu);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        // Ação Atalho Histórico
        View itemHistory = sheetView.findViewById(R.id.itemMenuHistory);
        if (itemHistory != null) {
            itemHistory.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(MainActivity.this, HistoryActivity.class));
            });
        }

        // Ação Atalho Configurações
        View itemSettings = sheetView.findViewById(R.id.itemMenuSettings);
        if (itemSettings != null) {
            itemSettings.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            });
        }

        // Ações dos Guias Educativos (Pop-ups explicativos centralizados para idosos)
        View itemAnvisa = sheetView.findViewById(R.id.itemMenuAnvisa);
        if (itemAnvisa != null) {
            itemAnvisa.setOnClickListener(v -> EducationalDialogHelper.showAnvisaDialog(MainActivity.this));
        }

        View itemNova = sheetView.findViewById(R.id.itemMenuNova);
        if (itemNova != null) {
            itemNova.setOnClickListener(v -> EducationalDialogHelper.showNovaDialog(MainActivity.this));
        }

        View itemNutriscore = sheetView.findViewById(R.id.itemMenuNutriscore);
        if (itemNutriscore != null) {
            itemNutriscore.setOnClickListener(v -> EducationalDialogHelper.showNutriscoreDialog(MainActivity.this));
        }

        View itemTransparency = sheetView.findViewById(R.id.itemMenuTransparency);
        if (itemTransparency != null) {
            itemTransparency.setOnClickListener(v -> EducationalDialogHelper.showTransparencyDialog(MainActivity.this));
        }

        // Ação Fechar Inferior
        View btnBottomClose = sheetView.findViewById(R.id.btnBottomClose);
        if (btnBottomClose != null) {
            btnBottomClose.setOnClickListener(v -> dialog.dismiss());
        }

        // Expande o BottomSheet automaticamente mantendo acessibilidade
        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        dialog.show();
    }
}
