package br.edu.scanner.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.TipoAlerta;

/**
 * Serviço de domínio responsável por aplicar as regras de rotulagem nutricional frontal
 * da ANVISA, em conformidade com a Resolução RDC nº 429/2020 e a Instrução Normativa IN nº 75/2020.
 *
 * Limites regulatórios por 100g (alimentos sólidos) ou 100ml (alimentos líquidos):
 *  - Açúcar adicionado: >= 15g (sólidos) / >= 7.5g (líquidos)
 *  - Gordura saturada:  >= 6g  (sólidos) / >= 3.0g (líquidos)
 *  - Sódio:             >= 600mg (sólidos) / >= 300mg (líquidos)
 *
 * É uma classe pura de domínio, sem dependência do Android SDK, permitindo testes unitários rápidos.
 */
public final class ClassificacaoAnvisa {

    // Limites regulamentares para alimentos sólidos (por 100g)
    public static final double LIMITE_ACUCAR_SOLIDO = 15.0;     // g/100g
    public static final double LIMITE_GORDURA_SOLIDO = 6.0;     // g/100g
    public static final double LIMITE_SODIO_SOLIDO = 600.0;     // mg/100g

    // Limites regulamentares para alimentos líquidos (por 100ml)
    public static final double LIMITE_ACUCAR_LIQUIDO = 7.5;     // g/100ml
    public static final double LIMITE_GORDURA_LIQUIDO = 3.0;    // g/100ml
    public static final double LIMITE_SODIO_LIQUIDO = 300.0;    // mg/100ml

    private ClassificacaoAnvisa() {
        // Utilitário de domínio estático
    }

    /**
     * Avalia os nutrientes de um produto e retorna a lista de alertas/lupas obrigatórios.
     *
     * @param nutrientes Tabela de nutrientes do produto (referenciada a 100g ou 100ml).
     * @param ehLiquido  Indica se o alimento deve ser avaliado como líquido (100ml) ou sólido (100g).
     * @return Lista imutável contendo os alertas aplicáveis ao produto.
     */
    public static List<Alerta> classificar(Nutrientes nutrientes, boolean ehLiquido) {
        if (nutrientes == null) {
            return Collections.emptyList();
        }

        List<Alerta> alertas = new ArrayList<>();

        double limiteAcucar = ehLiquido ? LIMITE_ACUCAR_LIQUIDO : LIMITE_ACUCAR_SOLIDO;
        double limiteGordura = ehLiquido ? LIMITE_GORDURA_LIQUIDO : LIMITE_GORDURA_SOLIDO;
        double limiteSodio = ehLiquido ? LIMITE_SODIO_LIQUIDO : LIMITE_SODIO_SOLIDO;

        // 1. Verificação de Açúcar Adicionado
        if (nutrientes.getAcucaresAdicionadosG() >= limiteAcucar) {
            alertas.add(new Alerta(
                    TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO,
                    String.format("Contém %.1fg de açúcares adicionados (limite: %.1fg)",
                            nutrientes.getAcucaresAdicionadosG(), limiteAcucar)
            ));
        }

        // 2. Verificação de Gordura Saturada
        if (nutrientes.getGordurasSaturadasG() >= limiteGordura) {
            alertas.add(new Alerta(
                    TipoAlerta.ALTO_EM_GORDURA_SATURADA,
                    String.format("Contém %.1fg de gorduras saturadas (limite: %.1fg)",
                            nutrientes.getGordurasSaturadasG(), limiteGordura)
            ));
        }

        // 3. Verificação de Sódio
        if (nutrientes.getSodioMg() >= limiteSodio) {
            alertas.add(new Alerta(
                    TipoAlerta.ALTO_EM_SODIO,
                    String.format("Contém %.0fmg de sódio (limite: %.0fmg)",
                            nutrientes.getSodioMg(), limiteSodio)
            ));
        }

        return Collections.unmodifiableList(alertas);
    }
}
