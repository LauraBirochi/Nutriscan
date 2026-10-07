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
        this.valorEnergeticoKcal = valorEnergeticoKcal;
        this.acucaresTotaisG = acucaresTotaisG;
        this.acucaresAdicionadosG = acucaresAdicionadosG;
        this.gordurasTotaisG = gordurasTotaisG;
        this.gordurasSaturadasG = gordurasSaturadasG;
        this.sodioMg = sodioMg;
        this.proteinasG = proteinasG;
        this.fibrasG = fibrasG;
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
