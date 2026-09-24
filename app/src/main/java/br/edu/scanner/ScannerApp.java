package br.edu.scanner;

import android.app.Application;

public class ScannerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Aplica o tema salvo (Claro ou Escuro) imediatamente na inicialização do app
        ThemeHelper.applyTheme(this);
    }
}
