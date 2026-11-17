package br.edu.scanner.presentation.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;

/**
 * ViewModel da tela de detalhes do produto.
 * Gerencia o estado reativo do {@link Produto}
 * e classificação regulatória da ANVISA independente do ciclo de vida da Activity.
 */
public class ProductDetailViewModel extends ViewModel {

    public enum AnvisaCardState {
        SEM_DADOS_NUTRICIONAIS,
        TABELA_INCOMPLETA,
        NOVA4_SEM_LUPAS,
        SAUDAVEL,
        COM_ALERTAS
    }

    private final SafeMutableLiveData<Produto> produtoLiveData = new SafeMutableLiveData<>();

    public ProductDetailViewModel() {
    }

    public void setInitialProduct(Produto produto) {
        if (produto != null && produtoLiveData.getValue() == null) {
            produtoLiveData.setValue(produto);
        }
    }

    public LiveData<Produto> getProdutoLiveData() {
        return produtoLiveData;
    }

    public static AnvisaCardState resolveAnvisaCardState(Produto produto) {
        if (produto != null && produto.possuiAlertasAnvisa()) {
            return AnvisaCardState.COM_ALERTAS;
        }
        if (produto == null || !hasValidNutrients(produto.getNutrientes())) {
            return AnvisaCardState.SEM_DADOS_NUTRICIONAIS;
        }
        if (!produto.getNutrientes().isAvaliacaoAnvisaCompleta()) {
            return AnvisaCardState.TABELA_INCOMPLETA;
        }
        if ("4".equals(produto.getNovaGroup())) {
            return AnvisaCardState.NOVA4_SEM_LUPAS;
        }
        return AnvisaCardState.SAUDAVEL;
    }

    public static String buildShareText(Produto produto) {
        if (produto == null) {
            return "";
        }
        return "Confira a análise nutricional de " + produto.getNome() +
                (produto.getMarca().isEmpty() ? "" : " (" + produto.getMarca() + ")") +
                ":\n- Alertas ANVISA: " + (produto.possuiAlertasAnvisa() ? produto.getAlertas().size() : "Nenhum") +
                "\n- NutriScore: " + (produto.getNutriScore() != null ? produto.getNutriScore() : "Não informada") +
                "\n- Código de barras: " + produto.getEan() +
                "\n\nAnalisado via Nutriscan.";
    }

    public static boolean hasValidNutrients(Nutrientes nut) {
        if (nut == null) return false;
        if (nut.isTabelaNutricionalPresente()) {
            return true;
        }
        return nut.getValorEnergeticoKcal() > 0
                || nut.getAcucaresTotaisG() > 0
                || nut.getGordurasTotaisG() > 0
                || nut.getSodioMg() > 0;
    }
}
