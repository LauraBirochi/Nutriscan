package br.edu.scanner;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.lifecycle.ViewModelProvider;
import android.content.res.ColorStateList;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.model.TipoAlerta;
import br.edu.scanner.presentation.viewmodel.AppViewModelFactory;
import br.edu.scanner.presentation.viewmodel.ProductDetailViewModel;

/**
 * Activity responsável por exibir a tela de resultado detalhada do produto escaneado.
 */
public class ProductDetailActivity extends BaseActivity {

    private static final String TAG = "ProductDetailActivity";

    public static final String EXTRA_PRODUTO = "extra_produto";
    public static final String EXTRA_FROM_SCAN = "extra_from_scan";

    private boolean isFromScan = false;

    private ImageView btnBack;
    private ImageView btnShare;

    private MaterialCardView cardProductImage;
    private ImageView ivProductImage;
    private ProgressBar progressImageLoading;
    private View layoutPlaceholderImagem;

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
    private MaterialCardView cardBadgeSugar;
    private MaterialCardView cardBadgeFat;
    private MaterialCardView cardBadgeSodium;
    private TextView tvAnvisaAlertVerdict;

    private TextView tvCaloriesValue;
    private TextView tvSugarValue;
    private TextView tvFatValue;
    private TextView tvSodiumValue;

    private TextView tvAnvisaPositiveText;
    private ImageView ivAnvisaPositiveIcon;

    private MaterialCardView cardIngredients;
    private LinearLayout layoutIngredientsHeader;
    private ImageView ivIngredientsChevron;
    private View dividerIngredients;
    private LinearLayout layoutIngredientsContent;
    private TextView tvIngredientsText;
    private boolean isIngredientsExpanded = true;

    private ProductDetailViewModel viewModel;

    public static Intent newIntent(Context context, Produto produto) {
        return newIntent(context, produto, false);
    }

    public static Intent newIntent(Context context, Produto produto, boolean fromScan) {
        Intent intent = new Intent(context, ProductDetailActivity.class);
        intent.putExtra(EXTRA_PRODUTO, produto);
        intent.putExtra(EXTRA_FROM_SCAN, fromScan);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_product_detail);

        if (getIntent() != null) {
            isFromScan = getIntent().getBooleanExtra(EXTRA_FROM_SCAN, false);
        }

        initViews();
        applySystemBarsPadding(findViewById(R.id.main), true);
        setupListeners();

        viewModel = new ViewModelProvider(this, AppViewModelFactory.getInstance(this))
                .get(ProductDetailViewModel.class);

        Produto extraProduto = getIntent() != null
                ? (Produto) getIntent().getSerializableExtra(EXTRA_PRODUTO)
                : null;
        if (extraProduto != null) {
            viewModel.setInitialProduct(extraProduto);
        }

        if (viewModel.getProdutoLiveData().getValue() == null) {
            Toast.makeText(this, "Nenhum dado do produto foi recebido.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        observeViewModel();
    }

    private void observeViewModel() {
        viewModel.getProdutoLiveData().observe(this, updated -> {
            if (updated != null) {
                renderProduct(updated);
            }
        });
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnShare = findViewById(R.id.btnShare);

        cardProductImage = findViewById(R.id.cardProductImage);
        ivProductImage = findViewById(R.id.ivProductImage);
        progressImageLoading = findViewById(R.id.progressImageLoading);
        layoutPlaceholderImagem = findViewById(R.id.layoutPlaceholderImagem);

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
        cardBadgeSugar = findViewById(R.id.cardBadgeSugar);
        cardBadgeFat = findViewById(R.id.cardBadgeFat);
        cardBadgeSodium = findViewById(R.id.cardBadgeSodium);
        tvAnvisaAlertVerdict = findViewById(R.id.tvAnvisaAlertVerdict);

        tvCaloriesValue = findViewById(R.id.tvCaloriesValue);
        tvSugarValue = findViewById(R.id.tvSugarValue);
        tvFatValue = findViewById(R.id.tvFatValue);
        tvSodiumValue = findViewById(R.id.tvSodiumValue);

        tvAnvisaPositiveText = findViewById(R.id.tvAnvisaPositiveText);
        ivAnvisaPositiveIcon = findViewById(R.id.ivAnvisaPositiveIcon);

        cardIngredients = findViewById(R.id.cardIngredients);
        layoutIngredientsHeader = findViewById(R.id.layoutIngredientsHeader);
        ivIngredientsChevron = findViewById(R.id.ivIngredientsChevron);
        dividerIngredients = findViewById(R.id.dividerIngredients);
        layoutIngredientsContent = findViewById(R.id.layoutIngredientsContent);
        tvIngredientsText = findViewById(R.id.tvIngredientsText);
    }

    private void renderProduct(Produto produtoAtual) {
        if (produtoAtual == null) {
            return;
        }

        // 1. Imagem Real do Produto via Glide
        setupProductImage(produtoAtual.getImageUrl());

        // 2. Cabeçalho
        tvProductName.setText(produtoAtual.getNome());
        String brandAndCategory = !produtoAtual.getMarca().isEmpty() ? produtoAtual.getMarca() : produtoAtual.getCategoria();
        String subtitle = !brandAndCategory.isEmpty() ? brandAndCategory : "Por 100g/100ml";
        tvProductWeight.setText(subtitle);

        // 3. Classificação NOVA
        setupNovaClassification(produtoAtual.getNovaGroup());

        // 4. Classificação Nutri-Score
        setupNutriscoreClassification(produtoAtual.getNutriScore());

        // 5. Classificação ANVISA (Lupas / Alertas)
        setupAnvisaClassification(produtoAtual);

        // 6. Tabela Nutricional
        setupNutritionalValues(produtoAtual.getNutrientes());

        // 7. Lista de Ingredientes
        setupIngredients(produtoAtual);
    }

    private void setupProductImage(String imageUrl) {
        setupProductImage(imageUrl, true);
    }

    private void setupProductImage(String imageUrl, boolean allowRetry) {
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            View.OnClickListener openFullImageListener = v -> showFullImageDialog(imageUrl);
            if (cardProductImage != null) {
                cardProductImage.setOnClickListener(openFullImageListener);
            }
            if (ivProductImage != null) {
                ivProductImage.setOnClickListener(openFullImageListener);
            }

            if (layoutPlaceholderImagem != null) {
                layoutPlaceholderImagem.setVisibility(View.GONE);
            }
            if (ivProductImage != null) {
                ivProductImage.setVisibility(View.VISIBLE);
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
                            Log.w(TAG, "Falha ao carregar imagem do produto: " + imageUrl, e);
                            if (allowRetry && !isFinishing() && !isDestroyed()) {
                                if (ivProductImage != null) {
                                    ivProductImage.postDelayed(() -> {
                                        if (!isFinishing() && !isDestroyed()) {
                                            setupProductImage(imageUrl, false);
                                        }
                                    }, 800L);
                                }
                                return false;
                            }

                            if (progressImageLoading != null) {
                                progressImageLoading.setVisibility(View.GONE);
                            }
                            if (ivProductImage != null) {
                                ivProductImage.setVisibility(View.GONE);
                            }
                            if (layoutPlaceholderImagem != null) {
                                layoutPlaceholderImagem.setVisibility(View.VISIBLE);
                            }
                            if (cardProductImage != null) {
                                cardProductImage.setOnClickListener(v -> setupProductImage(imageUrl, true));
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
                            if (layoutPlaceholderImagem != null) {
                                layoutPlaceholderImagem.setVisibility(View.GONE);
                            }
                            if (ivProductImage != null) {
                                ivProductImage.setVisibility(View.VISIBLE);
                                ivProductImage.setOnClickListener(openFullImageListener);
                            }
                            if (cardProductImage != null) {
                                cardProductImage.setOnClickListener(openFullImageListener);
                            }
                            return false;
                        }
                    })
                    .into(ivProductImage);
        } else {
            if (progressImageLoading != null) {
                progressImageLoading.setVisibility(View.GONE);
            }
            if (ivProductImage != null) {
                ivProductImage.setVisibility(View.GONE);
                ivProductImage.setOnClickListener(null);
            }
            if (layoutPlaceholderImagem != null) {
                layoutPlaceholderImagem.setVisibility(View.VISIBLE);
            }
            if (cardProductImage != null) {
                cardProductImage.setOnClickListener(null);
            }
        }
    }

    private void showFullImageDialog(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty() || isFinishing() || isDestroyed()) {
            return;
        }

        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);

        float density = getResources().getDisplayMetrics().density;
        int padding24 = (int) (24 * density);
        int size48 = (int) (48 * density);
        int padding12 = (int) (12 * density);
        int margin16 = (int) (16 * density);

        FrameLayout container = new FrameLayout(this);
        container.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        ImageView fullImageView = new ImageView(this);
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
        );
        fullImageView.setLayoutParams(imageParams);
        fullImageView.setAdjustViewBounds(false);
        fullImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        fullImageView.setPadding(padding24, padding24, padding24, padding24);

        ProgressBar progressBar = new ProgressBar(this);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        progressBar.setLayoutParams(progressParams);
        progressBar.setVisibility(View.VISIBLE);

        ImageView btnClose = new ImageView(this);
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
                size48,
                size48,
                Gravity.TOP | Gravity.END
        );
        closeParams.setMargins(margin16, margin16, margin16, margin16);
        btnClose.setLayoutParams(closeParams);
        btnClose.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        btnClose.setPadding(padding12, padding12, padding12, padding12);
        ImageViewCompat.setImageTintList(btnClose, ColorStateList.valueOf(Color.WHITE));
        btnClose.setContentDescription("Fechar imagem");

        container.addView(fullImageView);
        container.addView(progressBar);
        container.addView(btnClose);

        String highResUrl = imageUrl;
        if (imageUrl.contains(".400.jpg")) {
            highResUrl = imageUrl.replace(".400.jpg", ".full.jpg");
        } else if (imageUrl.contains(".200.jpg")) {
            highResUrl = imageUrl.replace(".200.jpg", ".full.jpg");
        }

        Glide.with(this)
                .load(highResUrl)
                .thumbnail(Glide.with(this).load(imageUrl)) // Exibe a versão já em cache instantaneamente
                .error(Glide.with(this).load(imageUrl))     // Fallback seguro caso a .full.jpg não exista
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
                        progressBar.setVisibility(View.GONE);
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
                        progressBar.setVisibility(View.GONE);
                        return false;
                    }
                })
                .into(fullImageView);

        dialog.setContentView(container);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0xFA000000)); // Quase opaco para foco total na imagem
            dialog.getWindow().setWindowAnimations(android.R.style.Animation_Toast); // Transição suave de fade sem deslocamentos
        }

        View.OnClickListener dismissListener = v -> dialog.dismiss();
        btnClose.setOnClickListener(dismissListener);
        fullImageView.setOnClickListener(dismissListener);
        container.setOnClickListener(dismissListener);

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
                tvNovaClassification.setText("Grupo 4: Ultraprocessado - Formulação industrial com aditivos, conservantes, adoçantes ou ingredientes refinados.");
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
            tvNutriscanClassification.setText("Classificação Nutri-Score não informada para este produto.");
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

        ProductDetailViewModel.AnvisaCardState cardState = ProductDetailViewModel.resolveAnvisaCardState(produto);

        if (cardState != ProductDetailViewModel.AnvisaCardState.COM_ALERTAS) {
            if (layoutAnvisaPositive != null) {
                layoutAnvisaPositive.setVisibility(View.VISIBLE);
            }
            if (layoutAnvisaAlerts != null) {
                layoutAnvisaAlerts.setVisibility(View.GONE);
            }

            switch (cardState) {
                case SEM_DADOS_NUTRICIONAIS:
                    applyCardTheme(cardAnvisa, ivAnvisaPositiveIcon, tvAnvisaPositiveText,
                            R.color.status_neutral_bg, R.color.status_neutral_stroke,
                            R.color.status_neutral_text, R.color.status_neutral_accent,
                            R.drawable.ic_info_outline);
                    if (tvAnvisaPositiveText != null) {
                        tvAnvisaPositiveText.setText("Informações nutricionais não cadastradas pelo fabricante na base de dados pública.");
                    }
                    break;
                case TABELA_INCOMPLETA:
                    applyCardTheme(cardAnvisa, ivAnvisaPositiveIcon, tvAnvisaPositiveText,
                            R.color.status_moderate_bg, R.color.status_moderate_stroke,
                            R.color.status_moderate_text, R.color.status_moderate_accent,
                            R.drawable.ic_warning_amber);
                    if (tvAnvisaPositiveText != null) {
                        tvAnvisaPositiveText.setText("Tabela nutricional incompleta na base pública (faltam açúcares, gordura saturada ou sódio para confirmar a ausência de lupas ANVISA).");
                    }
                    break;
                case NOVA4_SEM_LUPAS:
                    applyCardTheme(cardAnvisa, ivAnvisaPositiveIcon, tvAnvisaPositiveText,
                            R.color.status_moderate_bg, R.color.status_moderate_stroke,
                            R.color.status_moderate_text, R.color.status_moderate_accent,
                            R.drawable.ic_warning_amber);
                    if (tvAnvisaPositiveText != null) {
                        tvAnvisaPositiveText.setText("Sem lupas ANVISA para açúcares, gorduras sat. ou sódio; porém é ultraprocessado (NOVA 4) — atenção a aditivos e adoçantes.");
                    }
                    break;
                case SAUDAVEL:
                default:
                    applyCardTheme(cardAnvisa, ivAnvisaPositiveIcon, tvAnvisaPositiveText,
                            R.color.status_healthy_bg, R.color.status_healthy_stroke,
                            R.color.status_healthy_text, R.color.status_healthy_accent,
                            R.drawable.ic_check_circle);
                    if (tvAnvisaPositiveText != null) {
                        tvAnvisaPositiveText.setText("Produto dentro dos limites regulatórios saudáveis (sem excessos de açúcares, gorduras saturadas ou sódio).");
                    }
                    break;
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
            if (tvAnvisaAlertVerdict != null) {
                tvAnvisaAlertVerdict.setVisibility(View.VISIBLE);
                tvAnvisaAlertVerdict.setText(buildAnvisaVerdictText(hasSugar, hasFat, hasSodium));
            }
        }
    }

    private String buildAnvisaVerdictText(boolean hasSugar, boolean hasFat, boolean hasSodium) {
        List<String> excessos = new ArrayList<>(3);
        if (hasSugar) {
            excessos.add("açúcar");
        }
        if (hasFat) {
            excessos.add("gordura saturada");
        }
        if (hasSodium) {
            excessos.add("sódio");
        }
        if (excessos.isEmpty()) {
            return "Atenção: Este produto ultrapassa os limites recomendados de nutrientes críticos para a saúde.";
        }
        String joined;
        if (excessos.size() == 1) {
            joined = excessos.get(0);
        } else if (excessos.size() == 2) {
            joined = excessos.get(0) + " e " + excessos.get(1);
        } else {
            joined = excessos.get(0) + ", " + excessos.get(1) + " e " + excessos.get(2);
        }
        return "Atenção: Produto alto em " + joined + " acima do padrão seguro da ANVISA.";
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

    private void setupNutritionalValues(Nutrientes nut) {
        boolean hasData = ProductDetailViewModel.hasValidNutrients(nut);

        if (!hasData) {
            renderNutrientField(tvCaloriesValue, false, null);
            renderNutrientField(tvSugarValue, false, null);
            renderNutrientField(tvFatValue, false, null);
            renderNutrientField(tvSodiumValue, false, null);
            return;
        }

        renderNutrientField(tvCaloriesValue, nut.isCaloriasInformadas(),
                String.format(Locale.getDefault(), "%.0f kcal", nut.getValorEnergeticoKcal()));
        renderNutrientField(tvSugarValue, nut.isAcucaresInformados(),
                String.format(Locale.getDefault(), "%.1fg", nut.getAcucaresTotaisG()));
        renderNutrientField(tvFatValue, nut.isGordurasTotaisInformadas(),
                String.format(Locale.getDefault(), "%.1fg", nut.getGordurasTotaisG()));
        renderNutrientField(tvSodiumValue, nut.isSodioInformado(),
                String.format(Locale.getDefault(), "%.0fmg", nut.getSodioMg()));
    }

    private void renderNutrientField(@Nullable TextView field, boolean informed, @Nullable String formattedValue) {
        if (field == null) {
            return;
        }
        if (informed && formattedValue != null) {
            field.setText(formattedValue);
            field.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        } else {
            field.setText(getString(R.string.info_not_informed));
            field.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void setupIngredients(Produto produto) {
        if (cardIngredients == null || tvIngredientsText == null) {
            return;
        }

        if (produto != null && produto.hasIngredientes()) {
            tvIngredientsText.setText(produto.getIngredientes());
        } else {
            tvIngredientsText.setText("Lista de ingredientes não informada pelo fabricante na base de dados pública.");
        }

        View.OnClickListener toggleListener = v -> toggleIngredientsExpansion();
        if (layoutIngredientsHeader != null) {
            layoutIngredientsHeader.setOnClickListener(toggleListener);
        }
        cardIngredients.setOnClickListener(toggleListener);
    }

    private void toggleIngredientsExpansion() {
        isIngredientsExpanded = !isIngredientsExpanded;
        if (layoutIngredientsContent != null) {
            layoutIngredientsContent.setVisibility(isIngredientsExpanded ? View.VISIBLE : View.GONE);
        }
        if (dividerIngredients != null) {
            dividerIngredients.setVisibility(isIngredientsExpanded ? View.VISIBLE : View.GONE);
        }
        if (ivIngredientsChevron != null) {
            ivIngredientsChevron.animate().rotation(isIngredientsExpanded ? 0f : 180f).setDuration(200).start();
        }
    }

    private void setupListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> navigateBack());
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                navigateBack();
            }
        });

        if (btnShare != null) {
            btnShare.setOnClickListener(v -> shareProduct());
        }

        // Pop-ups explicativos centralizados ao tocar nos cards de classificação
        if (cardNova != null) {
            cardNova.setOnClickListener(v -> EducationalDialogHelper.showNovaDialog(this));
        }
        if (cardNutriscan != null) {
            cardNutriscan.setOnClickListener(v -> EducationalDialogHelper.showNutriscoreDialog(this));
        }
        if (cardAnvisa != null) {
            cardAnvisa.setOnClickListener(v -> EducationalDialogHelper.showAnvisaDialog(this));
        }
    }

    private void navigateBack() {
        if (isFromScan || isTaskRoot()) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        } else {
            finish();
        }
    }

    private void shareProduct() {
        Produto current = viewModel != null ? viewModel.getProdutoLiveData().getValue() : null;
        if (current == null) return;

        String shareText = ProductDetailViewModel.buildShareText(current);

        Intent sendIntent = new Intent();
        sendIntent.setAction(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        sendIntent.setType("text/plain");

        Intent shareIntent = Intent.createChooser(sendIntent, "Compartilhar análise");
        startActivity(shareIntent);
    }
}
