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
    private final String categoria;
    private final String nutriScore;
    private final String novaGroup;
    private final boolean liquido;
    private Nutrientes nutrientes;
    private List<Alerta> alertas;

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
        this.ean = Objects.requireNonNull(ean, "EAN não pode ser nulo");
        this.nome = (nome != null && !nome.isEmpty()) ? nome : "Produto sem nome";
        this.marca = (marca != null) ? marca : "";
        this.imageUrl = imageUrl;
        this.categoria = (categoria != null) ? categoria : "";
        this.nutriScore = nutriScore;
        this.novaGroup = novaGroup;
        this.liquido = liquido;
        this.nutrientes = nutrientes;
        this.alertas = (alertas != null) ? Collections.unmodifiableList(alertas) : Collections.emptyList();
    }

    public void updateNutrientes(Nutrientes novosNutrientes, List<Alerta> novosAlertas) {
        this.nutrientes = novosNutrientes;
        this.alertas = (novosAlertas != null) ? Collections.unmodifiableList(novosAlertas) : Collections.emptyList();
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

    public Nutrientes getNutrientes() {
        return nutrientes;
    }

    public List<Alerta> getAlertas() {
        return alertas;
    }

    /**
     * Retorna se o produto possui algum alerta de rotulagem frontal da ANVISA.
     */
    public boolean possuiAlertasAnvisa() {
        return !alertas.isEmpty();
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
