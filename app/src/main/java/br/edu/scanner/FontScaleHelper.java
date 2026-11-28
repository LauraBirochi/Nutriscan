package br.edu.scanner;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

public class FontScaleHelper {

    private static final String PREFS_NAME = "nutriscan_preferences";
    private static final String KEY_FONT_SCALE_INDEX = "font_scale_index";

    // Escalas de fonte disponíveis para acessibilidade
    public static final float[] FONT_SCALES = {0.85f, 1.0f, 1.15f, 1.30f, 1.45f, 1.65f, 1.85f};
    public static final String[] FONT_LABELS = {
            "Pequeno (85%)",
            "Padrão (100%)",
            "Médio (115%)",
            "Grande (130%)",
            "Muito Grande (145%)",
            "Super Grande (165%)",
            "Máximo (185%)"
    };

    /**
     * Retorna o índice da escala de fonte salva (padrão = 1, correspondente a 100%).
     */
    public static int getFontScaleIndex(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_FONT_SCALE_INDEX, 1);
    }

    /**
     * Salva o novo índice de escala de fonte.
     */
    public static void setFontScaleIndex(Context context, int index) {
        if (index < 0 || index >= FONT_SCALES.length) {
            return;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_FONT_SCALE_INDEX, index).apply();
    }

    /**
     * Retorna o multiplicador de escala correspondente ao índice configurado.
     */
    public static float getCurrentFontScale(Context context) {
        int index = getFontScaleIndex(context);
        if (index < 0 || index >= FONT_SCALES.length) {
            index = 1;
        }
        return FONT_SCALES[index];
    }

    /**
     * Aplica o multiplicador de fonte na configuração de contexto do Android.
     */
    public static Context wrapContext(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.fontScale = getCurrentFontScale(context);
        return context.createConfigurationContext(config);
    }
}
