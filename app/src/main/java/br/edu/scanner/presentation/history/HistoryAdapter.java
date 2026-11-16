package br.edu.scanner.presentation.history;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import br.edu.scanner.R;
import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Produto;
import br.edu.scanner.presentation.viewmodel.ProductDetailViewModel;

/**
 * Adapter para renderizar os cards de produtos escaneados recentemente no histórico.
 * Incorpora melhorias de acessibilidade para o público idoso e selos semânticos da ANVISA.
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    public interface OnProductClickListener {
        void onProductClick(Produto produto);
    }

    private final List<Produto> products = new ArrayList<>();
    private final OnProductClickListener clickListener;
    private final SimpleDateFormat fullDateFormat = new SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault());
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public HistoryAdapter(OnProductClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void setProducts(List<Produto> newProducts) {
        this.products.clear();
        if (newProducts != null) {
            this.products.addAll(newProducts);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_product, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Produto produto = products.get(position);
        holder.bind(produto, clickListener, fullDateFormat, timeFormat);
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final View cardView;
        private final ImageView imgProductIcon;
        private final TextView tvProductName;
        private final MaterialCardView badgeAnvisaStatus;
        private final ImageView ivBadgeIcon;
        private final TextView tvBadgeText;
        private final TextView tvScanDate;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardView = itemView.findViewById(R.id.cardHistoryItem);
            imgProductIcon = itemView.findViewById(R.id.imgProductIcon);
            tvProductName = itemView.findViewById(R.id.tvProductName);
            badgeAnvisaStatus = itemView.findViewById(R.id.badgeAnvisaStatus);
            ivBadgeIcon = itemView.findViewById(R.id.ivBadgeIcon);
            tvBadgeText = itemView.findViewById(R.id.tvBadgeText);
            tvScanDate = itemView.findViewById(R.id.tvScanDate);
        }

        void bind(
                Produto produto,
                OnProductClickListener listener,
                SimpleDateFormat fullDateFormat,
                SimpleDateFormat timeFormat
        ) {
            Context context = itemView.getContext();

            // 1. Nome e Marca (Melhoria 1.4: legibilidade com suporte a 2 linhas)
            String nome = produto.getNome();
            if (nome == null || nome.trim().isEmpty()) {
                nome = "Produto sem nome";
            }
            if (produto.getMarca() != null && !produto.getMarca().trim().isEmpty()) {
                tvProductName.setText(String.format("%s (%s)", nome, produto.getMarca()));
            } else {
                tvProductName.setText(nome);
            }

            // 2. Selo Resumido da ANVISA (Melhoria 1.2: valor central do app no histórico)
            setupAnvisaBadge(context, produto);

            // 3. Data Explícita de Escaneamento contra ambiguidade com validade (Melhoria 1.1)
            long timestamp = produto.getScannedAt();
            if (timestamp > 0) {
                if (DateUtils.isToday(timestamp)) {
                    tvScanDate.setText(String.format("Escaneado hoje às %s", timeFormat.format(new Date(timestamp))));
                } else if (DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS)) {
                    tvScanDate.setText(String.format("Escaneado ontem às %s", timeFormat.format(new Date(timestamp))));
                } else {
                    tvScanDate.setText(String.format("Escaneado em %s", fullDateFormat.format(new Date(timestamp))));
                }
            } else {
                tvScanDate.setText("Data de leitura não disponível");
            }

            // 4. Carregamento da Imagem do Produto via Glide com placeholder
            String imageUrl = produto.getImageUrl();
            if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                Glide.with(context)
                        .load(imageUrl)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .placeholder(R.drawable.ic_food_placeholder)
                        .error(R.drawable.ic_food_placeholder)
                        .centerInside()
                        .into(imgProductIcon);
            } else {
                imgProductIcon.setImageResource(R.drawable.ic_food_placeholder);
            }

            // 5. Clique no Card (Melhoria 1.5: afordância total)
            cardView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onProductClick(produto);
                }
            });
        }

        private void setupAnvisaBadge(Context context, Produto produto) {
            ProductDetailViewModel.AnvisaCardState cardState = ProductDetailViewModel.resolveAnvisaCardState(produto);

            switch (cardState) {
                case COM_ALERTAS:
                    List<Alerta> alertas = produto.getAlertas();
                    String alertText = (alertas.size() == 1)
                            ? alertas.get(0).getTipo().getDescricao()
                            : String.format(Locale.getDefault(), "%d Alertas ANVISA", alertas.size());
                    applyBadgeStyle(
                            context,
                            R.color.status_danger_bg,
                            R.color.status_danger_stroke,
                            R.color.status_danger_text,
                            R.color.status_danger_accent,
                            R.drawable.ic_warning_amber,
                            alertText
                    );
                    break;

                case NOVA4_SEM_LUPAS:
                    applyBadgeStyle(
                            context,
                            R.color.status_moderate_bg,
                            R.color.status_moderate_stroke,
                            R.color.status_moderate_text,
                            R.color.status_moderate_accent,
                            R.drawable.ic_warning_amber,
                            "Ultraprocessado (NOVA 4)"
                    );
                    break;

                case TABELA_INCOMPLETA:
                    applyBadgeStyle(
                            context,
                            R.color.status_moderate_bg,
                            R.color.status_moderate_stroke,
                            R.color.status_moderate_text,
                            R.color.status_moderate_accent,
                            R.drawable.ic_warning_amber,
                            "Tabela Incompleta"
                    );
                    break;

                case SAUDAVEL:
                    applyBadgeStyle(
                            context,
                            R.color.status_healthy_bg,
                            R.color.status_healthy_stroke,
                            R.color.status_healthy_text,
                            R.color.status_healthy_accent,
                            R.drawable.ic_check_circle,
                            "Sem Lupas ANVISA"
                    );
                    break;

                case SEM_DADOS_NUTRICIONAIS:
                default:
                    applyBadgeStyle(
                            context,
                            R.color.status_neutral_bg,
                            R.color.status_neutral_stroke,
                            R.color.status_neutral_text,
                            R.color.status_neutral_accent,
                            R.drawable.ic_info_outline,
                            "Tabela Pendente"
                    );
                    break;
            }
        }

        private void applyBadgeStyle(
                Context context,
                int bgColorRes,
                int strokeColorRes,
                int textColorRes,
                int accentColorRes,
                int iconDrawableRes,
                String text
        ) {
            badgeAnvisaStatus.setCardBackgroundColor(ContextCompat.getColor(context, bgColorRes));
            badgeAnvisaStatus.setStrokeColor(ContextCompat.getColor(context, strokeColorRes));
            tvBadgeText.setTextColor(ContextCompat.getColor(context, textColorRes));

            ivBadgeIcon.setImageResource(iconDrawableRes);
            ImageViewCompat.setImageTintList(ivBadgeIcon,
                    ColorStateList.valueOf(ContextCompat.getColor(context, accentColorRes)));

            tvBadgeText.setText(text);
            badgeAnvisaStatus.setVisibility(View.VISIBLE);
        }
    }
}
