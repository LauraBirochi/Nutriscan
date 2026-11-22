package br.edu.scanner;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;

/**
 * Utilitário responsável por exibir os pop-ups (diálogos) educativos e centralizados
 * para explicar cada uma das classificações de saúde (ANVISA, NOVA, Nutri-Score e Transparência),
 * especialmente estruturados para leitura clara e acessível do público idoso.
 */
public final class EducationalDialogHelper {

    private EducationalDialogHelper() {
        // Utilitário estático
    }

    /**
     * Exibe o diálogo explicativo sobre a Rotulagem Frontal da ANVISA (Lupas).
     */
    public static void showAnvisaDialog(Context context) {
        showBaseDialog(
                context,
                R.drawable.ic_warning_amber,
                R.color.status_warning_accent,
                "Rotulagem Frontal ANVISA",
                "Normas RDC 429/2020 e IN 75/2020",
                "No Brasil, todo alimento embalado que ultrapassar limites seguros de nutrientes críticos é obrigado pela ANVISA a exibir um selo em formato de lupa preta no painel frontal:",
                container -> {
                    addBlock(
                            context, container,
                            "Açúcar Adicionado (≥ 15g por 100g ou ≥ 7,5g por 100ml)",
                            "Alerta para o excesso de açúcares livres e xaropes adicionados pela indústria. Atenção redobrada para diabéticos e controle do peso.",
                            R.color.status_warning_bg, R.color.status_warning_stroke, R.color.status_warning_text
                    );
                    addBlock(
                            context, container,
                            "Gordura Saturada (≥ 6g por 100g ou ≥ 3g por 100ml)",
                            "Alerta para gorduras que aumentam o colesterol ruim (LDL) e sobrecarregam o coração e as artérias.",
                            R.color.status_warning_bg, R.color.status_warning_stroke, R.color.status_warning_text
                    );
                    addBlock(
                            context, container,
                            "Sódio (≥ 600mg por 100g ou ≥ 300mg por 100ml)",
                            "Alerta para excesso de sal. O consumo elevado de sódio é a principal causa da pressão alta e sobrecarga renal.",
                            R.color.status_warning_bg, R.color.status_warning_stroke, R.color.status_warning_text
                    );
                },
                "💡 Dica de Saúde: Quanto menos lupas o alimento tiver na embalagem, mais seguro e saudável ele é para a sua rotina!"
        );
    }

    /**
     * Exibe o diálogo explicativo sobre a Classificação NOVA (grau de processamento).
     */
    public static void showNovaDialog(Context context) {
        showBaseDialog(
                context,
                R.drawable.ic_info_outline,
                R.color.brand_primary,
                "Classificação NOVA",
                "Grau de Processamento Industrial (USP / OMS)",
                "Criada por cientistas da USP e adotada pela Organização Mundial da Saúde, a classificação NOVA ensina a priorizar comida de verdade separando os alimentos em 4 grupos:",
                container -> {
                    addBlock(
                            context, container,
                            "Grupo 1: In Natura ou Minimamente Processados",
                            "Frutas, legumes, verduras, grãos (arroz, feijão), carnes frescas, leite e ovos. São a base que deve compor a maior parte da sua alimentação.",
                            R.color.status_healthy_bg, R.color.status_healthy_stroke, R.color.status_healthy_text
                    );
                    addBlock(
                            context, container,
                            "Grupo 2: Ingredientes Culinários",
                            "Óleos, azeite, manteiga, sal e açúcar usados no preparo e tempero caseiro. Devem ser usados com moderação.",
                            R.color.status_good_bg, R.color.status_good_stroke, R.color.status_good_text
                    );
                    addBlock(
                            context, container,
                            "Grupo 3: Alimentos Processados",
                            "Conservas simples, queijos, pães artesanais e frutas em calda. São alimentos do Grupo 1 adicionados de sal ou açúcar para conservar.",
                            R.color.status_moderate_bg, R.color.status_moderate_stroke, R.color.status_moderate_text
                    );
                    addBlock(
                            context, container,
                            "Grupo 4: Alimentos Ultraprocessados",
                            "Refrigerantes, biscoitos recheados, salgadinhos de pacote, salsichas e comidas prontas. Formulações industriais cheias de aditivos, aromatizantes e corantes químicos. Evite!",
                            R.color.status_danger_bg, R.color.status_danger_stroke, R.color.status_danger_text
                    );
                },
                "💡 Dica de Ouro: Desembale menos e descasque mais! Priorize sempre alimentos do Grupo 1."
        );
    }

    /**
     * Exibe o diálogo explicativo sobre a escala Nutri-Score.
     */
    public static void showNutriscoreDialog(Context context) {
        showBaseDialog(
                context,
                R.drawable.ic_check_circle,
                R.color.status_healthy_accent,
                "Escala Nutri-Score",
                "Equilíbrio Nutricional Global (A até E)",
                "O Nutri-Score é uma pontuação internacional simplificada em 5 letras e cores que resume a qualidade geral do alimento por 100 gramas:",
                container -> {
                    addBlock(
                            context, container,
                            "Letras A e B (Tons de Verde)",
                            "Excelente e boa qualidade nutricional. Alimentos ricos em fibras, proteínas, frutas ou vegetais, com poucas calorias e pouco açúcar.",
                            R.color.status_healthy_bg, R.color.status_healthy_stroke, R.color.status_healthy_text
                    );
                    addBlock(
                            context, container,
                            "Letra C (Amarelo)",
                            "Qualidade nutricional intermediária. Alimento com equilíbrio moderado de nutrientes.",
                            R.color.status_moderate_bg, R.color.status_moderate_stroke, R.color.status_moderate_text
                    );
                    addBlock(
                            context, container,
                            "Letras D e E (Laranja e Vermelho)",
                            "Baixa qualidade nutricional. Alimentos com excesso de calorias, açúcar, gorduras saturadas ou sódio. Consumir apenas esporadicamente.",
                            R.color.status_danger_bg, R.color.status_danger_stroke, R.color.status_danger_text
                    );
                },
                "💡 Dica Prática: Ao escolher entre produtos similares no supermercado, dê preferência aos que possuem letras A ou B."
        );
    }

    /**
     * Exibe o diálogo explicativo sobre a transparência, fontes de dados e uso seguro.
     */
    public static void showTransparencyDialog(Context context) {
        showBaseDialog(
                context,
                R.drawable.ic_info_outline,
                R.color.text_secondary,
                "Sobre a Transparência",
                "Origem dos Dados & Compromisso com a Saúde",
                "O NutriScan é uma ferramenta educativa e independente para apoiar decisões alimentares conscientes no dia a dia:",
                container -> {
                    addBlock(
                            context, container,
                            "Catálogo Aberto Open Food Facts",
                            "Os dados nutricionais são consultados a partir do Open Food Facts (openfoodfacts.org), o maior banco colaborativo e público de alimentos do mundo.",
                            R.color.bg_card, R.color.divider_color, R.color.brand_primary
                    );
                    addBlock(
                            context, container,
                            "100% Independente e Sem Anúncios de Marcas",
                            "Não temos parceria comercial com fabricantes nem vendemos produtos. Nosso compromisso é exclusivo com o consumidor e sua saúde.",
                            R.color.bg_card, R.color.divider_color, R.color.brand_primary
                    );
                    addBlock(
                            context, container,
                            "Atenção a Alergias e Formulações",
                            "Os fabricantes podem alterar ingredientes ou tabelas sem aviso prévio. Em caso de restrições de saúde severas ou alergias, confira sempre a embalagem física impressa.",
                            R.color.bg_card, R.color.divider_color, R.color.brand_primary
                    );
                },
                "💡 Dica: O aplicativo serve como apoio educativo. Em caso de dúvidas clínicas sobre dieta, consulte sempre um nutricionista ou médico."
        );
    }

    private interface BlocksBuilder {
        void buildBlocks(LinearLayout container);
    }

    private static void showBaseDialog(
            Context context,
            @DrawableRes int iconRes,
            @ColorRes int iconTintRes,
            String title,
            String subtitle,
            String introText,
            BlocksBuilder blocksBuilder,
            String tipText
    ) {
        if (context == null) return;
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            if (act.isFinishing() || act.isDestroyed()) {
                return;
            }
        }

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_educational_info, null);
        dialog.setContentView(view);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        // Configuração dos campos do cabeçalho
        ImageView ivIcon = view.findViewById(R.id.ivDialogIcon);
        TextView tvTitle = view.findViewById(R.id.tvDialogTitle);
        TextView tvSubtitle = view.findViewById(R.id.tvDialogSubtitle);
        ImageView btnClose = view.findViewById(R.id.btnCloseDialog);

        if (ivIcon != null) {
            ivIcon.setImageResource(iconRes);
            ivIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context, iconTintRes)));
        }
        if (tvTitle != null) {
            tvTitle.setText(title);
        }
        if (tvSubtitle != null) {
            tvSubtitle.setText(subtitle);
        }

        // Configuração do conteúdo
        TextView tvIntro = view.findViewById(R.id.tvDialogIntro);
        if (tvIntro != null) {
            tvIntro.setText(introText);
        }

        LinearLayout layoutBlocks = view.findViewById(R.id.layoutDialogBlocks);
        if (layoutBlocks != null && blocksBuilder != null) {
            layoutBlocks.removeAllViews();
            blocksBuilder.buildBlocks(layoutBlocks);
        }

        TextView tvTip = view.findViewById(R.id.tvDialogTip);
        if (tvTip != null) {
            tvTip.setText(tipText);
        }

        // Ações de fechamento
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        View btnUnderstand = view.findViewById(R.id.btnDialogUnderstand);
        if (btnUnderstand != null) {
            btnUnderstand.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private static void addBlock(
            Context context,
            LinearLayout container,
            String title,
            String description,
            @ColorRes int bgTintRes,
            @ColorRes int strokeTintRes,
            @ColorRes int titleColorRes
    ) {
        MaterialCardView card = new MaterialCardView(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dpToPx(context, 8);
        card.setLayoutParams(params);
        card.setCardBackgroundColor(ContextCompat.getColor(context, bgTintRes));
        card.setStrokeColor(ContextCompat.getColor(context, strokeTintRes));
        card.setStrokeWidth(dpToPx(context, 1));
        card.setRadius(dpToPx(context, 10));
        card.setCardElevation(0);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(context, 10);
        layout.setPadding(pad, pad, pad, pad);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(ContextCompat.getColor(context, titleColorRes));

        TextView tvDesc = new TextView(context);
        tvDesc.setText(description);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvDesc.setLineSpacing(dpToPx(context, 2), 1.0f);
        tvDesc.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        descParams.topMargin = dpToPx(context, 3);
        tvDesc.setLayoutParams(descParams);

        layout.addView(tvTitle);
        layout.addView(tvDesc);
        card.addView(layout);
        container.addView(card);
    }

    private static int dpToPx(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
