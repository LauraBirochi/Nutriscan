package br.edu.scanner;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Gerenciador centralizado de preferências do usuário para o NutriScan.
 */
public class PreferencesHelper {

    private static final String PREFS_NAME = "nutriscan_preferences";
    private static final String KEY_VIBRATION_ENABLED = "vibration_enabled";
    private static final String KEY_HISTORY_ENABLED = "history_enabled";
    private static final String KEY_ONBOARDING_COMPLETED = "onboarding_completed";

    /**
     * Retorna se a vibração ao escanear está ativada (padrão: true).
     */
    public static boolean isVibrationEnabled(Context context) {
        if (context == null) return true;
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_VIBRATION_ENABLED, true);
    }

    /**
     * Salva a preferência de vibração ao escanear.
     */
    public static void setVibrationEnabled(Context context, boolean enabled) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply();
    }

    /**
     * Retorna se o histórico de escaneamento está ativado (padrão: true).
     */
    public static boolean isHistoryEnabled(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_HISTORY_ENABLED, true);
    }

    /**
     * Salva a preferência do histórico de escaneamento.
     */
    public static void setHistoryEnabled(Context context, boolean enabled) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_HISTORY_ENABLED, enabled).apply();
    }

    /**
     * Retorna se o fluxo inicial de boas-vindas (Onboarding) já foi concluído (padrão: false).
     */
    public static boolean isOnboardingCompleted(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false);
    }

    /**
     * Salva o estado de conclusão do Onboarding.
     */
    public static void setOnboardingCompleted(Context context, boolean completed) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply();
    }
}
