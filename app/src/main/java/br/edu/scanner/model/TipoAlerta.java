package br.edu.scanner.model;

/**
 * Tipos de rotulagem nutricional frontal (lupas de advertência)
 * regulamentadas pela ANVISA (RDC nº 429/2020 e IN nº 75/2020).
 */
public enum TipoAlerta {
    ALTO_EM_ACUCAR_ADICIONADO("Alto em Açúcar Adicionado"),
    ALTO_EM_GORDURA_SATURADA("Alto em Gordura Saturada"),
    ALTO_EM_SODIO("Alto em Sódio");

    private final String descricao;

    TipoAlerta(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
