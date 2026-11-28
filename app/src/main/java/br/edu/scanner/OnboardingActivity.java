package br.edu.scanner;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.card.MaterialCardView;

import java.util.Arrays;
import java.util.List;

/**
 * Activity responsável pelo fluxo de boas-vindas (Onboarding) em 3 etapas,
 * projetada com acessibilidade para o público idoso (alvos táteis amplos,
 * suporte a fontes ampliadas com rolagem segura e contraste semântico).
 */
public class OnboardingActivity extends BaseActivity {

    public static final String EXTRA_FROM_SETTINGS = "extra_from_settings";
    private static final int REQUEST_CAMERA_PERMISSION = 201;

    private boolean isFromSettings = false;

    private TextView tvOnboardingStep;
    private TextView btnSkipOnboarding;
    private ViewPager2 viewPagerOnboarding;
    private LinearLayout layoutOnboardingDots;
    private Button btnNextOnboarding;
    private Button btnPrevOnboarding;

    private List<OnboardingPage> pages;

    public static Intent newIntent(Context context, boolean fromSettings) {
        Intent intent = new Intent(context, OnboardingActivity.class);
        intent.putExtra(EXTRA_FROM_SETTINGS, fromSettings);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding);

        if (getIntent() != null) {
            isFromSettings = getIntent().getBooleanExtra(EXTRA_FROM_SETTINGS, false);
        }

        applySystemBarsPadding(findViewById(R.id.main), true);
        initViews();
        setupPages();
        setupViewPager();
        setupListeners();
    }

    private void initViews() {
        tvOnboardingStep = findViewById(R.id.tvOnboardingStep);
        btnSkipOnboarding = findViewById(R.id.btnSkipOnboarding);
        viewPagerOnboarding = findViewById(R.id.viewPagerOnboarding);
        layoutOnboardingDots = findViewById(R.id.layoutOnboardingDots);
        btnNextOnboarding = findViewById(R.id.btnNextOnboarding);
        btnPrevOnboarding = findViewById(R.id.btnPrevOnboarding);
    }

    private void setupPages() {
        pages = Arrays.asList(
                new OnboardingPage(
                        R.drawable.ic_onboarding_scan_anvisa,
                        "Alimentação consciente na palma da mão",
                        "Aponte a câmera para o código de barras de qualquer alimento ou bebida embalada e descubra em segundos se possui excesso de açúcar, gordura saturada ou sódio, segundo as regras oficiais da ANVISA.",
                        "Sem termos difíceis: traduzimos a tabela nutricional para você.",
                        R.color.status_healthy_bg,
                        R.color.status_healthy_stroke,
                        R.color.status_healthy_text,
                        R.color.status_healthy_accent,
                        R.drawable.ic_check_circle,
                        null
                ),
                new OnboardingPage(
                        R.drawable.ic_onboarding_open_data,
                        "Informação pública, transparente e colaborativa",
                        "O NutriScan consulta o Open Food Facts, um banco de dados global, aberto e gratuito — como uma enciclopédia alimentar criada por voluntários do mundo inteiro.",
                        "⚠️ Por se tratar de uma base pública, produtos muito novos, importados ou de pequenos produtores locais podem não estar cadastrados ou ter informações incompletas.",
                        R.color.status_moderate_bg,
                        R.color.status_moderate_stroke,
                        R.color.status_moderate_text,
                        R.color.status_moderate_accent,
                        R.drawable.ic_warning_amber,
                        "Somos 100% independentes: não temos vínculo com fabricantes de alimentos."
                ),
                new OnboardingPage(
                        R.drawable.ic_onboarding_offline_privacy,
                        "Consulte no mercado, mesmo sem sinal",
                        "Seus últimos 30 produtos escaneados ficam salvos diretamente no seu aparelho para você comparar no supermercado sem precisar de internet. Nenhum dado pessoal seu é coletado.",
                        "No próximo passo, solicitaremos acesso à câmera apenas para escanear os códigos.",
                        R.color.status_healthy_bg,
                        R.color.status_healthy_stroke,
                        R.color.status_healthy_text,
                        R.color.status_healthy_accent,
                        R.drawable.ic_info_outline,
                        null
                )
        );
    }

    private void setupViewPager() {
        OnboardingAdapter adapter = new OnboardingAdapter(pages);
        viewPagerOnboarding.setAdapter(adapter);
        updatePageUI(0);

        viewPagerOnboarding.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updatePageUI(position);
            }
        });
    }

    private void setupListeners() {
        if (btnSkipOnboarding != null) {
            btnSkipOnboarding.setOnClickListener(v -> completeOnboarding(false));
        }

        if (btnNextOnboarding != null) {
            btnNextOnboarding.setOnClickListener(v -> {
                int current = viewPagerOnboarding.getCurrentItem();
                if (current < pages.size() - 1) {
                    viewPagerOnboarding.setCurrentItem(current + 1, true);
                } else {
                    completeOnboarding(true);
                }
            });
        }

        if (btnPrevOnboarding != null) {
            btnPrevOnboarding.setOnClickListener(v -> {
                int current = viewPagerOnboarding.getCurrentItem();
                if (current > 0) {
                    viewPagerOnboarding.setCurrentItem(current - 1, true);
                }
            });
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                int current = viewPagerOnboarding.getCurrentItem();
                if (current > 0) {
                    viewPagerOnboarding.setCurrentItem(current - 1, true);
                } else {
                    finish();
                }
            }
        });
    }

    private void updatePageUI(int position) {
        int total = pages.size();
        boolean isLastPage = (position == total - 1);

        if (tvOnboardingStep != null) {
            tvOnboardingStep.setText("Passo " + (position + 1) + " de " + total);
        }

        if (btnSkipOnboarding != null) {
            btnSkipOnboarding.setVisibility(isLastPage ? View.INVISIBLE : View.VISIBLE);
        }

        if (btnPrevOnboarding != null) {
            btnPrevOnboarding.setVisibility(position > 0 ? View.VISIBLE : View.GONE);
        }

        if (btnNextOnboarding != null) {
            btnNextOnboarding.setText(isLastPage ? "Entendi, Vamos Começar!" : "Próximo");
        }

        renderDotIndicators(position, total);
    }

    private void renderDotIndicators(int activeIndex, int total) {
        if (layoutOnboardingDots == null) {
            return;
        }
        layoutOnboardingDots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int dotHeight = (int) (8 * density);
        int activeWidth = (int) (24 * density);
        int inactiveWidth = (int) (8 * density);
        int horizontalMargin = (int) (4 * density);

        for (int i = 0; i < total; i++) {
            View dot = new View(this);
            boolean isActive = (i == activeIndex);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    isActive ? activeWidth : inactiveWidth,
                    dotHeight
            );
            params.setMargins(horizontalMargin, 0, horizontalMargin, 0);
            dot.setLayoutParams(params);
            dot.setBackgroundResource(isActive
                    ? R.drawable.bg_onboarding_dot_active
                    : R.drawable.bg_onboarding_dot_inactive);
            layoutOnboardingDots.addView(dot);
        }
    }

    private void completeOnboarding(boolean requestCameraIfPending) {
        PreferencesHelper.setOnboardingCompleted(this, true);

        if (requestCameraIfPending
                && !isFromSettings
                && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION
            );
            return;
        }

        navigateAfterOnboarding();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            navigateAfterOnboarding();
        }
    }

    private void navigateAfterOnboarding() {
        if (isFromSettings) {
            finish();
            return;
        }
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private static final class OnboardingPage {
        @DrawableRes final int iconRes;
        final String title;
        final String description;
        final String highlightText;
        @ColorRes final int highlightBgColorRes;
        @ColorRes final int highlightStrokeColorRes;
        @ColorRes final int highlightTextColorRes;
        @ColorRes final int highlightAccentColorRes;
        @DrawableRes final int highlightIconRes;
        @Nullable final String secondaryNote;

        OnboardingPage(
                @DrawableRes int iconRes,
                String title,
                String description,
                String highlightText,
                @ColorRes int highlightBgColorRes,
                @ColorRes int highlightStrokeColorRes,
                @ColorRes int highlightTextColorRes,
                @ColorRes int highlightAccentColorRes,
                @DrawableRes int highlightIconRes,
                @Nullable String secondaryNote
        ) {
            this.iconRes = iconRes;
            this.title = title;
            this.description = description;
            this.highlightText = highlightText;
            this.highlightBgColorRes = highlightBgColorRes;
            this.highlightStrokeColorRes = highlightStrokeColorRes;
            this.highlightTextColorRes = highlightTextColorRes;
            this.highlightAccentColorRes = highlightAccentColorRes;
            this.highlightIconRes = highlightIconRes;
            this.secondaryNote = secondaryNote;
        }
    }

    private static final class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.PageViewHolder> {

        private final List<OnboardingPage> pages;

        OnboardingAdapter(List<OnboardingPage> pages) {
            this.pages = pages;
        }

        @NonNull
        @Override
        public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_onboarding_page, parent, false);
            return new PageViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
            holder.bind(pages.get(position));
        }

        @Override
        public int getItemCount() {
            return pages != null ? pages.size() : 0;
        }

        static final class PageViewHolder extends RecyclerView.ViewHolder {
            private final ImageView ivIcon;
            private final TextView tvTitle;
            private final TextView tvDescription;
            private final MaterialCardView cardHighlight;
            private final ImageView ivHighlightIcon;
            private final TextView tvHighlight;
            private final MaterialCardView cardSecondaryNote;
            private final TextView tvSecondaryNote;

            PageViewHolder(@NonNull View itemView) {
                super(itemView);
                ivIcon = itemView.findViewById(R.id.ivOnboardingIcon);
                tvTitle = itemView.findViewById(R.id.tvOnboardingTitle);
                tvDescription = itemView.findViewById(R.id.tvOnboardingDescription);
                cardHighlight = itemView.findViewById(R.id.cardOnboardingHighlight);
                ivHighlightIcon = itemView.findViewById(R.id.ivOnboardingHighlightIcon);
                tvHighlight = itemView.findViewById(R.id.tvOnboardingHighlight);
                cardSecondaryNote = itemView.findViewById(R.id.cardOnboardingSecondaryNote);
                tvSecondaryNote = itemView.findViewById(R.id.tvOnboardingSecondaryNote);
            }

            void bind(OnboardingPage page) {
                Context context = itemView.getContext();
                ivIcon.setImageResource(page.iconRes);
                tvTitle.setText(page.title);
                tvDescription.setText(page.description);

                cardHighlight.setCardBackgroundColor(ContextCompat.getColor(context, page.highlightBgColorRes));
                cardHighlight.setStrokeColor(ContextCompat.getColor(context, page.highlightStrokeColorRes));
                ivHighlightIcon.setImageResource(page.highlightIconRes);
                ImageViewCompat.setImageTintList(
                        ivHighlightIcon,
                        ColorStateList.valueOf(ContextCompat.getColor(context, page.highlightAccentColorRes))
                );
                tvHighlight.setText(page.highlightText);
                tvHighlight.setTextColor(ContextCompat.getColor(context, page.highlightTextColorRes));

                if (page.secondaryNote != null && !page.secondaryNote.trim().isEmpty()) {
                    cardSecondaryNote.setVisibility(View.VISIBLE);
                    tvSecondaryNote.setText(page.secondaryNote);
                } else {
                    cardSecondaryNote.setVisibility(View.GONE);
                }
            }
        }
    }
}
