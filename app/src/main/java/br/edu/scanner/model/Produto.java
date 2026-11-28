package br.edu.scanner.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Entidade central de domínio que representa um produto alimentício catalogado.
 *
 * Desacoplada de bibliotecas de rede, banco de dados ou da câmera,
 * contendo apenas os dados e invariantes de negócio.
 */
public class Produto implements Serializable {

    private final String ean;
    private final String nome;
    private final String marca;
    private final String imageUrl;
    private final String imageNutritionUrl;
    private final String categoria;
    private final String nutriScore;
    private final String novaGroup;
    private final boolean liquido;
    private final Nutrientes nutrientes;
    private final List<Alerta> alertas;
    private final String ingredientes;
    private volatile long scannedAt;

    public Produto(
            String ean,
            String nome,
            String marca,
            String imageUrl,
            String categoria,
            String nutriScore,
            String novaGroup,
            boolean liquido,
            Nutrientes nutrientes,
            List<Alerta> alertas
    ) {
        this(ean, nome, marca, imageUrl, null, categoria, nutriScore, novaGroup, liquido, nutrientes, alertas, null);
    }

    public Produto(
            String ean,
            String nome,
            String marca,
            String imageUrl,
            String imageNutritionUrl,
            String categoria,
            String nutriScore,
            String novaGroup,
            boolean liquido,
            Nutrientes nutrientes,
            List<Alerta> alertas
    ) {
        this(ean, nome, marca, imageUrl, imageNutritionUrl, categoria, nutriScore, novaGroup, liquido, nutrientes, alertas, null);
    }

    public Produto(
            String ean,
            String nome,
            String marca,
            String imageUrl,
            String imageNutritionUrl,
            String categoria,
            String nutriScore,
            String novaGroup,
            boolean liquido,
            Nutrientes nutrientes,
            List<Alerta> alertas,
            String ingredientes
    ) {
        this.ean = Objects.requireNonNull(ean, "EAN não pode ser nulo");
        this.nome = (nome != null && !nome.isEmpty()) ? nome : "Produto sem nome";
        this.marca = (marca != null) ? marca : "";
        this.imageUrl = imageUrl;
        this.imageNutritionUrl = imageNutritionUrl;
        this.categoria = (categoria != null) ? categoria : "";
        this.nutriScore = nutriScore;
        this.novaGroup = novaGroup;
        this.liquido = liquido;
        this.nutrientes = nutrientes;
        this.alertas = (alertas != null) ? Collections.unmodifiableList(alertas) : Collections.emptyList();
        this.ingredientes = (ingredientes != null && !ingredientes.trim().isEmpty()) ? ingredientes.trim() : null;
        this.scannedAt = System.currentTimeMillis();
    }

    public String getEan() {
        return ean;
    }

    public String getNome() {
        return nome;
    }

    public String getMarca() {
        return marca;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getImageNutritionUrl() {
        return imageNutritionUrl;
    }

    public String getCategoria() {
        return categoria;
    }

    public String getNutriScore() {
        return nutriScore;
    }

    public String getNovaGroup() {
        return novaGroup;
    }

    public boolean isLiquido() {
        return liquido;
    }

    public boolean hasDadosNutricionais() {
        return nutrientes != null && nutrientes.isTabelaNutricionalPresente();
    }

    public Nutrientes getNutrientes() {
        return nutrientes;
    }

    public List<Alerta> getAlertas() {
        return alertas;
    }

    public String getIngredientes() {
        return ingredientes;
    }

    public boolean hasIngredientes() {
        return ingredientes != null && !ingredientes.trim().isEmpty();
    }

    /**
     * Indica se o produto possui ao menos uma informação útil visível na tela de detalhes
     * (NOVA, Nutri-Score, alertas ANVISA, nutrientes visíveis ou lista de ingredientes),
     * impedindo a gravação de registros 100% "Não informado" no histórico.
     */
    public boolean hasConteudoInformativo() {
        boolean hasNova = novaGroup != null && !novaGroup.trim().isEmpty();
        boolean hasScore = nutriScore != null && !nutriScore.trim().isEmpty();
        boolean hasNutrienteVisivel = nutrientes != null && nutrientes.hasNutrienteVisivelInformado();
        return hasNova || hasScore || possuiAlertasAnvisa() || hasNutrienteVisivel || hasIngredientes();
    }

    /**
     * Retorna se o produto possui algum alerta de rotulagem frontal da ANVISA.
     */
    public boolean possuiAlertasAnvisa() {
        return !alertas.isEmpty();
    }

    public long getScannedAt() {
        return scannedAt;
    }

    public void setScannedAt(long scannedAt) {
        this.scannedAt = scannedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Produto produto = (Produto) o;
        return Objects.equals(ean, produto.ean);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ean);
    }

    @Override
    public String toString() {
        return "Produto{" +
                "ean='" + ean + '\'' +
                ", nome='" + nome + '\'' +
                ", marca='" + marca + '\'' +
                ", nutriScore='" + nutriScore + '\'' +
                ", alertas=" + alertas.size() +
                '}';
    }
}
