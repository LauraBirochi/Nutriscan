package br.edu.scanner;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import android.content.res.ColorStateList;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.Locale;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.model.TipoAlerta;

/**
 * Activity responsável por exibir a tela de resultado detalhada do produto escaneado.
 */
public class ProductDetailActivity extends BaseActivity {

    public static final String EXTRA_PRODUTO = "extra_produto";

    private ImageView btnBack;
    private ImageView btnShare;

    private MaterialCardView cardProductImage;
    private ImageView ivProductImage;
    private ProgressBar progressImageLoading;
    private TextView tvPlaceholderImagem;

    private TextView tvProductName;
    private TextView tvProductWeight;

    private MaterialCardView cardNova;
    private ImageView ivNovaStatusIcon;
    private TextView tvNovaClassification;

    private MaterialCardView cardNutriscan;
    private ImageView ivNutriscanStatusIcon;
    private TextView tvNutriscanClassification;

    private MaterialCardView cardAnvisa;
    private LinearLayout layoutAnvisaPositive;
    private LinearLayout layoutAnvisaAlerts;
    private TextView tvAnvisaHeader;
    private LinearLayout layoutAnvisaBadges;
    private MaterialCardView cardBadgeSugar;
    private MaterialCardView cardBadgeFat;
    private MaterialCardView cardBadgeSodium;

    private TextView tvCaloriesValue;
    private TextView tvSugarValue;
    private TextView tvFatValue;
    private TextView tvSodiumValue;
    private MaterialButton btnAlternatives;

    private MaterialCardView cardOcrScanPrompt;
    private TextView tvAnvisaPositiveText;
    private ImageView ivAnvisaPositiveIcon;

    private Produto produto;

    private final ActivityResultLauncher<Intent> ocrScanLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Nutrientes ocrNut = (Nutrientes) result.getData().getSerializableExtra(OcrScanActivity.EXTRA_NUTRIENTES_RESULT);
                    if (ocrNut != null && produto != null) {
                        List<Alerta> novosAlertas = br.edu.scanner.domain.ClassificacaoAnvisa.classificar(ocrNut, produto.isLiquido());
                        produto.updateNutrientes(ocrNut, novosAlertas);
                        loadProductData();
                        Toast.makeText(this, "Tabela nutricional atualizada e classificada com sucesso!", Toast.LENGTH_LONG).show();
                    }
                }
            });

    public static Intent newIntent(Context context, Produto produto) {
        Intent intent = new Intent(context, ProductDetailActivity.class);
        intent.putExtra(EXTRA_PRODUTO, produto);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_product_detail);

        initViews();
        setupWindowInsets();
        loadProductData();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnShare = findViewById(R.id.btnShare);

        cardProductImage = findViewById(R.id.cardProductImage);
        ivProductImage = findViewById(R.id.ivProductImage);
        progressImageLoading = findViewById(R.id.progressImageLoading);
        tvPlaceholderImagem = findViewById(R.id.tvPlaceholderImagem);

        tvProductName = findViewById(R.id.tvProductName);
        tvProductWeight = findViewById(R.id.tvProductWeight);

        cardNova = findViewById(R.id.cardNova);
        ivNovaStatusIcon = findViewById(R.id.ivNovaStatusIcon);
        tvNovaClassification = findViewById(R.id.tvNovaClassification);

        cardNutriscan = findViewById(R.id.cardNutriscan);
        ivNutriscanStatusIcon = findViewById(R.id.ivNutriscanStatusIcon);
        tvNutriscanClassification = findViewById(R.id.tvNutriscanClassification);

        cardAnvisa = findViewById(R.id.cardAnvisa);
        layoutAnvisaPositive = findViewById(R.id.layoutAnvisaPositive);
        layoutAnvisaAlerts = findViewById(R.id.layoutAnvisaAlerts);
        tvAnvisaHeader = findViewById(R.id.tvAnvisaHeader);
        layoutAnvisaBadges = findViewById(R.id.layoutAnvisaBadges);
        cardBadgeSugar = findViewById(R.id.cardBadgeSugar);
        cardBadgeFat = findViewById(R.id.cardBadgeFat);
        cardBadgeSodium = findViewById(R.id.cardBadgeSodium);

        tvCaloriesValue = findViewById(R.id.tvCaloriesValue);
        tvSugarValue = findViewById(R.id.tvSugarValue);
        tvFatValue = findViewById(R.id.tvFatValue);
        tvSodiumValue = findViewById(R.id.tvSodiumValue);
        btnAlternatives = findViewById(R.id.btnAlternatives);

        cardOcrScanPrompt = findViewById(R.id.cardOcrScanPrompt);
        tvAnvisaPositiveText = findViewById(R.id.tvAnvisaPositiveText);
        ivAnvisaPositiveIcon = findViewById(R.id.ivAnvisaPositiveIcon);
    }

    private void setupWindowInsets() {
        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            int initialPaddingLeft = mainView.getPaddingLeft();
            int initialPaddingTop = mainView.getPaddingTop();
            int initialPaddingRight = mainView.getPaddingRight();
            int initialPaddingBottom = mainView.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, windowInsets) -> {
                Insets insets = windowInsets.getInsets(
                        WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
                );
                v.setPadding(
                        initialPaddingLeft + insets.left,
                        initialPaddingTop + insets.top,
                        initialPaddingRight + insets.right,
                        initialPaddingBottom + insets.bottom
                );
                return windowInsets;
            });
        }
    }

    private void loadProductData() {
        if (produto == null && getIntent() != null && getIntent().hasExtra(EXTRA_PRODUTO)) {
            produto = (Produto) getIntent().getSerializableExtra(EXTRA_PRODUTO);
        }

        if (produto == null) {
            Toast.makeText(this, "Nenhum dado do produto foi recebido.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 1. Imagem Real do Produto via Glide
        setupProductImage(produto.getImageUrl());

        // 2. Cabeçalho
        tvProductName.setText(produto.getNome());
        String brandAndCategory = !produto.getMarca().isEmpty() ? produto.getMarca() : produto.getCategoria();
        tvProductWeight.setText(!brandAndCategory.isEmpty() ? brandAndCategory : "Por 100g/100ml");

        // 3. Classificação NOVA
        setupNovaClassification(produto.getNovaGroup());

        // 4. Classificação Nutri-Score / NutriScan
        setupNutriscoreClassification(produto.getNutriScore());

        // 5. Classificação ANVISA (Lupas / Alertas)
        setupAnvisaClassification(produto);

        // 6. Tabela Nutricional
        setupNutritionalValues(produto.getNutrientes());
    }

    private void setupProductImage(String imageUrl) {
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            if (tvPlaceholderImagem != null) {
                tvPlaceholderImagem.setVisibility(View.GONE);
            }
            if (progressImageLoading != null) {
                progressImageLoading.setVisibility(View.VISIBLE);
            }

            Glide.with(this)
                    .load(imageUrl)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .listener(new RequestListener<Drawable>() {
                        @Override
                        public boolean onLoadFailed(
                                @Nullable GlideException e,
                                Object model,
                                Target<Drawable> target,
                                boolean isFirstResource
                        ) {
                            if (progressImageLoading != null) {
                                progressImageLoading.setVisibility(View.GONE);
                            }
                            if (tvPlaceholderImagem != null) {
                                tvPlaceholderImagem.setVisibility(View.VISIBLE);
                            }
                            return false;
                        }

                        @Override
                        public boolean onResourceReady(
                                Drawable resource,
                                Object model,
                                Target<Drawable> target,
                                DataSource dataSource,
                                boolean isFirstResource
                        ) {
                            if (progressImageLoading != null) {
                                progressImageLoading.setVisibility(View.GONE);
                            }
                            if (tvPlaceholderImagem != null) {
                                tvPlaceholderImagem.setVisibility(View.GONE);
                            }
                            return false;
                        }
                    })
                    .into(ivProductImage);

            if (cardProductImage != null) {
                cardProductImage.setOnClickListener(v -> showFullImageDialog(imageUrl));
            }
        } else {
            if (progressImageLoading != null) {
                progressImageLoading.setVisibility(View.GONE);
            }
            if (tvPlaceholderImagem != null) {
                tvPlaceholderImagem.setVisibility(View.VISIBLE);
            }
        }
    }

    private void showFullImageDialog(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty() || isFinishing() || isDestroyed()) {
            return;
        }

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ImageView fullImageView = new ImageView(this);
        fullImageView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        fullImageView.setAdjustViewBounds(true);
        fullImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        fullImageView.setPadding(24, 24, 24, 24);

        Glide.with(this)
                .load(imageUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .into(fullImageView);

        dialog.setContentView(fullImageView);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0xCC000000)); // Fundo escuro translúcido
            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        fullImageView.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void setupNovaClassification(String novaGroup) {
        if (novaGroup == null || novaGroup.trim().isEmpty()) {
            applyCardTheme(cardNova, ivNovaStatusIcon, tvNovaClassification,
                    R.color.status_neutral_bg, R.color.status_neutral_stroke,
                    R.color.status_neutral_text, R.color.status_neutral_accent,
                    R.drawable.ic_info_outline);
            tvNovaClassification.setText("Classificação NOVA não informada para este produto.");
            return;
        }

        switch (novaGroup.trim()) {
            case "1":
                applyCardTheme(cardNova, ivNovaStatusIcon, tvNovaClassification,
                        R.color.status_healthy_bg, R.color.status_healthy_stroke,
                        R.color.status_healthy_text, R.color.status_healthy_accent,
                        R.drawable.ic_check_circle);
                tvNovaClassification.setText("Grupo 1: Alimentos in natura ou minimamente processados.");
                break;
            case "2":
                applyCardTheme(cardNova, ivNovaStatusIcon, tvNovaClassification,
                        R.color.status_good_bg, R.color.status_good_stroke,
                        R.color.status_good_text, R.color.status_good_accent,
                        R.drawable.ic_check_circle);
                tvNovaClassification.setText("Grupo 2: Ingredientes culinários processados.");
                break;
            case "3":
                applyCardTheme(cardNova, ivNovaStatusIcon, tvNovaClassification,
                        R.color.status_moderate_bg, R.color.status_moderate_stroke,
                        R.color.status_moderate_text, R.color.status_moderate_accent,
                        R.drawable.ic_warning_amber);
                tvNovaClassification.setText("Grupo 3: Alimentos processados.");
                break;
            case "4":
                applyCardTheme(cardNova, ivNovaStatusIcon, tvNovaClassification,
                        R.color.status_danger_bg, R.color.status_danger_stroke,
                        R.color.status_danger_text, R.color.status_danger_accent,
                        R.drawable.ic_error_outline);
                tvNovaClassification.setText("Grupo 4: Ultraprocessado - Alto em açúcares, gorduras e aditivos.");
                break;
            default:
                applyCardTheme(cardNova, ivNovaStatusIcon, tvNovaClassification,
                        R.color.status_neutral_bg, R.color.status_neutral_stroke,
                        R.color.status_neutral_text, R.color.status_neutral_accent,
                        R.drawable.ic_info_outline);
                tvNovaClassification.setText("Grupo " + novaGroup + ": Classificação NOVA informada.");
                break;
        }
    }

    private void setupNutriscoreClassification(String nutriScore) {
        if (nutriScore == null || nutriScore.trim().isEmpty()) {
            applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                    R.color.status_neutral_bg, R.color.status_neutral_stroke,
                    R.color.status_neutral_text, R.color.status_neutral_accent,
                    R.drawable.ic_info_outline);
            tvNutriscanClassification.setText("Classificação NutriScan não disponível para este produto.");
            return;
        }

        String score = nutriScore.trim().toUpperCase(Locale.ROOT);
        switch (score) {
            case "A":
                applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                        R.color.status_healthy_bg, R.color.status_healthy_stroke,
                        R.color.status_healthy_text, R.color.status_healthy_accent,
                        R.drawable.ic_check_circle);
                tvNutriscanClassification.setText("Classificação A: Excelente qualidade nutricional.");
                break;
            case "B":
                applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                        R.color.status_good_bg, R.color.status_good_stroke,
                        R.color.status_good_text, R.color.status_good_accent,
                        R.drawable.ic_check_circle);
                tvNutriscanClassification.setText("Classificação B: Boa qualidade nutricional.");
                break;
            case "C":
                applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                        R.color.status_moderate_bg, R.color.status_moderate_stroke,
                        R.color.status_moderate_text, R.color.status_moderate_accent,
                        R.drawable.ic_warning_amber);
                tvNutriscanClassification.setText("Classificação C: Qualidade nutricional moderada.");
                break;
            case "D":
                applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                        R.color.status_warning_bg, R.color.status_warning_stroke,
                        R.color.status_warning_text, R.color.status_warning_accent,
                        R.drawable.ic_warning_amber);
                tvNutriscanClassification.setText("Classificação D: Baixa qualidade nutricional - Consumir com moderação.");
                break;
            case "E":
                applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                        R.color.status_danger_bg, R.color.status_danger_stroke,
                        R.color.status_danger_text, R.color.status_danger_accent,
                        R.drawable.ic_error_outline);
                tvNutriscanClassification.setText("Classificação E: Muito baixa qualidade nutricional - Evitar consumo frequente.");
                break;
            default:
                applyCardTheme(cardNutriscan, ivNutriscanStatusIcon, tvNutriscanClassification,
                        R.color.status_neutral_bg, R.color.status_neutral_stroke,
                        R.color.status_neutral_text, R.color.status_neutral_accent,
                        R.drawable.ic_info_outline);
                tvNutriscanClassification.setText("Classificação " + score + " calculada.");
                break;
        }
    }

    private void setupAnvisaClassification(Produto produto) {
        boolean hasSugar = false;
        boolean hasFat = false;
        boolean hasSodium = false;

        for (Alerta alerta : produto.getAlertas()) {
            if (alerta.getTipo() == TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO) {
                hasSugar = true;
            } else if (alerta.getTipo() == TipoAlerta.ALTO_EM_GORDURA_SATURADA) {
                hasFat = true;
            } else if (alerta.getTipo() == TipoAlerta.ALTO_EM_SODIO) {
                hasSodium = true;
            }
        }

        if (cardBadgeSugar != null) {
            cardBadgeSugar.setVisibility(hasSugar ? View.VISIBLE : View.GONE);
        }
        if (cardBadgeFat != null) {
            cardBadgeFat.setVisibility(hasFat ? View.VISIBLE : View.GONE);
        }
        if (cardBadgeSodium != null) {
            cardBadgeSodium.setVisibility(hasSodium ? View.VISIBLE : View.GONE);
        }

        boolean hasNutritionalData = hasValidNutrients(produto.getNutrientes());

        if (!hasNutritionalData) {
            if (cardAnvisa != null) {
                cardAnvisa.setCardBackgroundColor(ContextCompat.getColor(this, R.color.status_neutral_bg));
                cardAnvisa.setStrokeColor(ContextCompat.getColor(this, R.color.status_neutral_stroke));
            }
            if (layoutAnvisaPositive != null) {
                layoutAnvisaPositive.setVisibility(View.VISIBLE);
            }
            if (layoutAnvisaAlerts != null) {
                layoutAnvisaAlerts.setVisibility(View.GONE);
            }
            if (ivAnvisaPositiveIcon != null) {
                ivAnvisaPositiveIcon.setImageResource(R.drawable.ic_info_outline);
                ImageViewCompat.setImageTintList(ivAnvisaPositiveIcon, ColorStateList.valueOf(ContextCompat.getColor(this, R.color.status_neutral_accent)));
            }
            if (tvAnvisaPositiveText != null) {
                tvAnvisaPositiveText.setText("Tabela nutricional pendente na base pública. Escaneie o rótulo para calcular os selos.");
                tvAnvisaPositiveText.setTextColor(ContextCompat.getColor(this, R.color.status_neutral_text));
            }
        } else if (!produto.possuiAlertasAnvisa()) {
            if (cardAnvisa != null) {
                cardAnvisa.setCardBackgroundColor(ContextCompat.getColor(this, R.color.status_healthy_bg));
                cardAnvisa.setStrokeColor(ContextCompat.getColor(this, R.color.status_healthy_stroke));
            }
            if (layoutAnvisaPositive != null) {
                layoutAnvisaPositive.setVisibility(View.VISIBLE);
            }
            if (layoutAnvisaAlerts != null) {
                layoutAnvisaAlerts.setVisibility(View.GONE);
            }
            if (ivAnvisaPositiveIcon != null) {
                ivAnvisaPositiveIcon.setImageResource(R.drawable.ic_check_circle);
                ImageViewCompat.setImageTintList(ivAnvisaPositiveIcon, ColorStateList.valueOf(ContextCompat.getColor(this, R.color.status_healthy_accent)));
            }
            if (tvAnvisaPositiveText != null) {
                tvAnvisaPositiveText.setText("Produto dentro dos limites regulatórios saudáveis (sem excessos de açúcares, gorduras ou sódio).");
                tvAnvisaPositiveText.setTextColor(ContextCompat.getColor(this, R.color.status_healthy_text));
            }
        } else {
            int alertCount = (hasSugar ? 1 : 0) + (hasFat ? 1 : 0) + (hasSodium ? 1 : 0);
            if (cardAnvisa != null) {
                if (alertCount >= 2) {
                    cardAnvisa.setCardBackgroundColor(ContextCompat.getColor(this, R.color.status_danger_bg));
                    cardAnvisa.setStrokeColor(ContextCompat.getColor(this, R.color.status_danger_stroke));
                } else {
                    cardAnvisa.setCardBackgroundColor(ContextCompat.getColor(this, R.color.status_warning_bg));
                    cardAnvisa.setStrokeColor(ContextCompat.getColor(this, R.color.status_warning_stroke));
                }
            }
            if (layoutAnvisaPositive != null) {
                layoutAnvisaPositive.setVisibility(View.GONE);
            }
            if (layoutAnvisaAlerts != null) {
                layoutAnvisaAlerts.setVisibility(View.VISIBLE);
            }
            if (tvAnvisaHeader != null) {
                tvAnvisaHeader.setText("ALTO EM:");
            }
        }
    }

    private void applyCardTheme(
            @Nullable MaterialCardView card,
            @Nullable ImageView icon,
            @Nullable TextView textView,
            @ColorRes int bgColorRes,
            @ColorRes int strokeColorRes,
            @ColorRes int textColorRes,
            @ColorRes int accentColorRes,
            @DrawableRes int iconDrawableRes
    ) {
        if (card != null) {
            card.setCardBackgroundColor(ContextCompat.getColor(this, bgColorRes));
            card.setStrokeColor(ContextCompat.getColor(this, strokeColorRes));
        }
        if (icon != null) {
            icon.setImageResource(iconDrawableRes);
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(ContextCompat.getColor(this, accentColorRes)));
        }
        if (textView != null) {
            textView.setTextColor(ContextCompat.getColor(this, textColorRes));
        }
    }

    private boolean hasValidNutrients(Nutrientes nut) {
        return nut != null && (nut.getValorEnergeticoKcal() > 0
                || nut.getAcucaresTotaisG() > 0
                || nut.getGordurasTotaisG() > 0
                || nut.getSodioMg() > 0);
    }

    private void setupNutritionalValues(Nutrientes nut) {
        boolean hasData = hasValidNutrients(nut);

        if (cardOcrScanPrompt != null) {
            if (!hasData) {
                cardOcrScanPrompt.setVisibility(View.VISIBLE);
                cardOcrScanPrompt.setOnClickListener(v -> {
                    Intent intent = new Intent(this, OcrScanActivity.class);
                    ocrScanLauncher.launch(intent);
                });
            } else {
                cardOcrScanPrompt.setVisibility(View.GONE);
            }
        }

        if (!hasData) {
            tvCaloriesValue.setText("--");
            tvSugarValue.setText("--");
            tvFatValue.setText("--");
            tvSodiumValue.setText("--");
            return;
        }

        tvCaloriesValue.setText(String.format(Locale.getDefault(), "%.0f kcal", nut.getValorEnergeticoKcal()));
        tvSugarValue.setText(String.format(Locale.getDefault(), "%.1fg", nut.getAcucaresTotaisG()));
        tvFatValue.setText(String.format(Locale.getDefault(), "%.1fg", nut.getGordurasTotaisG()));
        tvSodiumValue.setText(String.format(Locale.getDefault(), "%.0fmg", nut.getSodioMg()));
    }

    private void setupListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnShare != null) {
            btnShare.setOnClickListener(v -> shareProduct());
        }

        if (btnAlternatives != null) {
            btnAlternatives.setOnClickListener(v -> {
                Toast.makeText(this, "Buscando alternativas mais saudáveis...", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void shareProduct() {
        if (produto == null) return;

        String shareText = "Confira a análise nutricional de " + produto.getNome() +
                (produto.getMarca().isEmpty() ? "" : " (" + produto.getMarca() + ")") +
                ":\n- Alertas ANVISA: " + (produto.possuiAlertasAnvisa() ? produto.getAlertas().size() : "Nenhum") +
                "\n- NutriScore: " + (produto.getNutriScore() != null ? produto.getNutriScore() : "N/D") +
                "\n- Código de barras: " + produto.getEan() +
                "\n\nAnalisado via Nutriscan.";

        Intent sendIntent = new Intent();
        sendIntent.setAction(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        sendIntent.setType("text/plain");

        Intent shareIntent = Intent.createChooser(sendIntent, "Compartilhar análise");
        startActivity(shareIntent);
    }
}
