package br.edu.scanner;

import android.app.Application;

public class ScannerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Inicializa o cache de rede HTTP (P-04)
        br.edu.scanner.data.api.ApiClient.initCache(getCacheDir());

        // Aplica o tema salvo (Claro ou Escuro) imediatamente na inicialização do app
        ThemeHelper.applyTheme(this);
    }
}
