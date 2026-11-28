package br.edu.scanner.model;

import java.io.Serializable;

/**
 * Representa a tabela de informação nutricional de um alimento
 * calculada na base padrão regulamentar (por 100g para sólidos ou 100ml para líquidos).
 */
public class Nutrientes implements Serializable {

    private final double valorEnergeticoKcal;
    private final double acucaresTotaisG;
    private final double acucaresAdicionadosG;
    private final double gordurasTotaisG;
    private final double gordurasSaturadasG;
    private final double sodioMg;
    private final double proteinasG;
    private final double fibrasG;
    private final boolean tabelaNutricionalPresente;
    private final boolean acucaresInformados;
    private final Boolean gordurasSaturadasInformadas;
    private final Boolean sodioInformado;
    private final Boolean caloriasInformadas;
    private final Boolean gordurasTotaisInformadas;

    public Nutrientes(
            double valorEnergeticoKcal,
            double acucaresTotaisG,
            double acucaresAdicionadosG,
            double gordurasTotaisG,
            double gordurasSaturadasG,
            double sodioMg,
            double proteinasG,
            double fibrasG
    ) {
        this(valorEnergeticoKcal, acucaresTotaisG, acucaresAdicionadosG,
                gordurasTotaisG, gordurasSaturadasG, sodioMg, proteinasG, fibrasG,
                true, true, true, true, true, true);
    }

    public Nutrientes(
            double valorEnergeticoKcal,
            double acucaresTotaisG,
            double acucaresAdicionadosG,
            double gordurasTotaisG,
            double gordurasSaturadasG,
            double sodioMg,
            double proteinasG,
            double fibrasG,
            boolean tabelaNutricionalPresente
    ) {
        this(valorEnergeticoKcal, acucaresTotaisG, acucaresAdicionadosG,
                gordurasTotaisG, gordurasSaturadasG, sodioMg, proteinasG, fibrasG,
                tabelaNutricionalPresente, tabelaNutricionalPresente,
                tabelaNutricionalPresente, tabelaNutricionalPresente,
                tabelaNutricionalPresente, tabelaNutricionalPresente);
    }

    public Nutrientes(
            double valorEnergeticoKcal,
            double acucaresTotaisG,
            double acucaresAdicionadosG,
            double gordurasTotaisG,
            double gordurasSaturadasG,
            double sodioMg,
            double proteinasG,
            double fibrasG,
            boolean tabelaNutricionalPresente,
            boolean acucaresInformados,
            boolean gordurasSaturadasInformadas,
            boolean sodioInformado
    ) {
        this(valorEnergeticoKcal, acucaresTotaisG, acucaresAdicionadosG,
                gordurasTotaisG, gordurasSaturadasG, sodioMg, proteinasG, fibrasG,
                tabelaNutricionalPresente, acucaresInformados, gordurasSaturadasInformadas,
                sodioInformado, null, null);
    }

    public Nutrientes(
            double valorEnergeticoKcal,
            double acucaresTotaisG,
            double acucaresAdicionadosG,
            double gordurasTotaisG,
            double gordurasSaturadasG,
            double sodioMg,
            double proteinasG,
            double fibrasG,
            boolean tabelaNutricionalPresente,
            boolean acucaresInformados,
            boolean gordurasSaturadasInformadas,
            boolean sodioInformado,
            Boolean caloriasInformadas,
            Boolean gordurasTotaisInformadas
    ) {
        this.valorEnergeticoKcal = valorEnergeticoKcal;
        this.acucaresTotaisG = acucaresTotaisG;
        this.acucaresAdicionadosG = acucaresAdicionadosG;
        this.gordurasTotaisG = gordurasTotaisG;
        this.gordurasSaturadasG = gordurasSaturadasG;
        this.sodioMg = sodioMg;
        this.proteinasG = proteinasG;
        this.fibrasG = fibrasG;
        this.tabelaNutricionalPresente = tabelaNutricionalPresente;
        this.acucaresInformados = acucaresInformados;
        this.gordurasSaturadasInformadas = gordurasSaturadasInformadas;
        this.sodioInformado = sodioInformado;
        this.caloriasInformadas = caloriasInformadas;
        this.gordurasTotaisInformadas = gordurasTotaisInformadas;
    }

    public double getValorEnergeticoKcal() {
        return valorEnergeticoKcal;
    }

    public double getAcucaresTotaisG() {
        return acucaresTotaisG;
    }

    public double getAcucaresAdicionadosG() {
        return acucaresAdicionadosG;
    }

    public double getGordurasTotaisG() {
        return gordurasTotaisG;
    }

    public double getGordurasSaturadasG() {
        return gordurasSaturadasG;
    }

    public double getSodioMg() {
        return sodioMg;
    }

    public double getProteinasG() {
        return proteinasG;
    }

    public double getFibrasG() {
        return fibrasG;
    }

    public boolean isTabelaNutricionalPresente() {
        return tabelaNutricionalPresente;
    }

    public boolean isAcucaresInformados() {
        return acucaresInformados;
    }

    public boolean isGordurasSaturadasInformadas() {
        return gordurasSaturadasInformadas != null ? gordurasSaturadasInformadas : tabelaNutricionalPresente;
    }

    public boolean isSodioInformado() {
        return sodioInformado != null ? sodioInformado : tabelaNutricionalPresente;
    }

    public boolean isCaloriasInformadas() {
        return caloriasInformadas != null ? caloriasInformadas : tabelaNutricionalPresente;
    }

    public boolean isGordurasTotaisInformadas() {
        if (gordurasTotaisInformadas != null) {
            return gordurasTotaisInformadas;
        }
        return isGordurasSaturadasInformadas() || gordurasTotaisG > 0.0;
    }

    /**
     * Indica se todos os três nutrientes críticos exigidos pela ANVISA (açúcares, gordura saturada e sódio)
     * foram informados ou inferidos com segurança, evitando falsos negativos em tabelas parciais.
     */
    public boolean isAvaliacaoAnvisaCompleta() {
        return tabelaNutricionalPresente
                && acucaresInformados
                && isGordurasSaturadasInformadas()
                && isSodioInformado();
    }

    /**
     * Indica se pelo menos um nutriente exibido ou avaliado na tela de detalhes foi informado.
     */
    public boolean hasNutrienteVisivelInformado() {
        return tabelaNutricionalPresente && (
                isCaloriasInformadas()
                || isAcucaresInformados()
                || isGordurasTotaisInformadas()
                || isGordurasSaturadasInformadas()
                || isSodioInformado()
        );
    }

    @Override
    public String toString() {
        return "Nutrientes{" +
                "valorEnergeticoKcal=" + valorEnergeticoKcal +
                ", acucaresAdicionadosG=" + acucaresAdicionadosG +
                ", gordurasSaturadasG=" + gordurasSaturadasG +
                ", sodioMg=" + sodioMg +
                '}';
    }
}
