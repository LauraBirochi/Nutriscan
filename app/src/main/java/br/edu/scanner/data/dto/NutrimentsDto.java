package br.edu.scanner.data.dto;

import com.google.gson.annotations.SerializedName;

/**
 * DTO para os valores nutricionais retornados pelo Open Food Facts.
 * Todos os valores base referem-se à porção de 100g ou 100ml.
 */
public class NutrimentsDto {

    @SerializedName("energy-kcal_100g")
    private Double energyKcal100g;

    @SerializedName("energy-kcal")
    private Double energyKcal;

    @SerializedName("energy_100g")
    private Double energy100g;

    @SerializedName("sugars_100g")
    private Double sugars100g;

    @SerializedName("sugars")
    private Double sugars;

    @SerializedName("added-sugars_100g")
    private Double addedSugars100g;

    @SerializedName("added-sugars")
    private Double addedSugars;

    @SerializedName("fat_100g")
    private Double fat100g;

    @SerializedName("fat")
    private Double fat;

    @SerializedName("saturated-fat_100g")
    private Double saturatedFat100g;

    @SerializedName("saturated-fat")
    private Double saturatedFat;

    @SerializedName("sodium_100g")
    private Double sodium100g; // em gramas na API

    @SerializedName("sodium")
    private Double sodium;

    @SerializedName("salt_100g")
    private Double salt100g; // em gramas na API

    @SerializedName("salt")
    private Double salt;

    @SerializedName("proteins_100g")
    private Double proteins100g;

    @SerializedName("proteins")
    private Double proteins;

    @SerializedName("fiber_100g")
    private Double fiber100g;

    @SerializedName("fiber")
    private Double fiber;

    public Double getEnergyKcal100g() {
        if (energyKcal100g != null) return energyKcal100g;
        if (energyKcal != null) return energyKcal;
        if (energy100g != null) {
            // Conversão aproximada se vier apenas em kJ (1 kcal ~ 4.184 kJ)
            return energy100g > 100 ? energy100g / 4.184 : energy100g;
        }
        return null;
    }

    public Double getSugars100g() {
        return sugars100g != null ? sugars100g : sugars;
    }

    public Double getAddedSugars100g() {
        return addedSugars100g != null ? addedSugars100g : addedSugars;
    }

    public Double getFat100g() {
        return fat100g != null ? fat100g : fat;
    }

    public Double getSaturatedFat100g() {
        return saturatedFat100g != null ? saturatedFat100g : saturatedFat;
    }

    public Double getSodium100g() {
        return sodium100g != null ? sodium100g : sodium;
    }

    public Double getSalt100g() {
        return salt100g != null ? salt100g : salt;
    }

    public Double getProteins100g() {
        return proteins100g != null ? proteins100g : proteins;
    }

    public Double getFiber100g() {
        return fiber100g != null ? fiber100g : fiber;
    }

    /**
     * Retorna se este DTO possui pelo menos um nutriente válido cadastrado.
     */
    public boolean hasAnyNutrient() {
        return getEnergyKcal100g() != null
                || getSugars100g() != null
                || getFat100g() != null
                || getSaturatedFat100g() != null
                || getSodium100g() != null
                || getSalt100g() != null
                || getProteins100g() != null;
    }

    /**
     * Retorna se este DTO possui a tríade mandatória para a classificação de rotulagem frontal ANVISA:
     * Açúcares, Gordura Saturada e Sódio/Sal.
     */
    public boolean hasAnvisaCoreNutrients() {
        boolean hasSugar = getSugars100g() != null;
        boolean hasSatFat = getSaturatedFat100g() != null;
        boolean hasSodium = getSodium100g() != null || getSalt100g() != null;
        return hasSugar && hasSatFat && hasSodium;
    }
}
