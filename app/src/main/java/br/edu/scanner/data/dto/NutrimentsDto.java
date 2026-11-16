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

    @SerializedName("carbohydrates_100g")
    private Double carbohydrates100g;

    @SerializedName("carbohydrates")
    private Double carbohydrates;

    @SerializedName("energy-kj_100g")
    private Double energyKj100g;

    @SerializedName("energy-kj")
    private Double energyKj;

    // Campos para produtos preparados / solúveis (ex: achocolatados em pó, pós para preparo)
    @SerializedName("energy-kcal_prepared_100g")
    private Double energyKcalPrepared100g;

    @SerializedName("energy-kcal_prepared")
    private Double energyKcalPrepared;

    @SerializedName("energy_prepared_100g")
    private Double energyPrepared100g;

    @SerializedName("energy-kj_prepared_100g")
    private Double energyKjPrepared100g;

    @SerializedName("energy-kj_prepared")
    private Double energyKjPrepared;

    @SerializedName("sugars_prepared_100g")
    private Double sugarsPrepared100g;

    @SerializedName("sugars_prepared")
    private Double sugarsPrepared;

    @SerializedName("added-sugars_prepared_100g")
    private Double addedSugarsPrepared100g;

    @SerializedName("added-sugars_prepared")
    private Double addedSugarsPrepared;

    @SerializedName("fat_prepared_100g")
    private Double fatPrepared100g;

    @SerializedName("fat_prepared")
    private Double fatPrepared;

    @SerializedName("saturated-fat_prepared_100g")
    private Double saturatedFatPrepared100g;

    @SerializedName("saturated-fat_prepared")
    private Double saturatedFatPrepared;

    @SerializedName("sodium_prepared_100g")
    private Double sodiumPrepared100g;

    @SerializedName("sodium_prepared")
    private Double sodiumPrepared;

    @SerializedName("salt_prepared_100g")
    private Double saltPrepared100g;

    @SerializedName("salt_prepared")
    private Double saltPrepared;

    @SerializedName("proteins_prepared_100g")
    private Double proteinsPrepared100g;

    @SerializedName("proteins_prepared")
    private Double proteinsPrepared;

    @SerializedName("fiber_prepared_100g")
    private Double fiberPrepared100g;

    @SerializedName("fiber_prepared")
    private Double fiberPrepared;

    @SerializedName("carbohydrates_prepared_100g")
    private Double carbohydratesPrepared100g;

    @SerializedName("carbohydrates_prepared")
    private Double carbohydratesPrepared;

    // Campos por porção (muito comuns em produtos brasileiros sem cálculo automático de 100g)
    @SerializedName("energy-kcal_serving")
    private Double energyKcalServing;

    @SerializedName("energy-kj_serving")
    private Double energyKjServing;

    @SerializedName("sugars_serving")
    private Double sugarsServing;

    @SerializedName("added-sugars_serving")
    private Double addedSugarsServing;

    @SerializedName("fat_serving")
    private Double fatServing;

    @SerializedName("saturated-fat_serving")
    private Double saturatedFatServing;

    @SerializedName("sodium_serving")
    private Double sodiumServing;

    @SerializedName("salt_serving")
    private Double saltServing;

    @SerializedName("proteins_serving")
    private Double proteinsServing;

    @SerializedName("fiber_serving")
    private Double fiberServing;

    @SerializedName("carbohydrates_serving")
    private Double carbohydratesServing;

    @SerializedName("sodium_unit")
    private String sodiumUnit;

    private transient Double servingQuantityGrams;

    public void setServingQuantityGrams(Double servingQuantityGrams) {
        this.servingQuantityGrams = (servingQuantityGrams != null && servingQuantityGrams > 0.1)
                ? servingQuantityGrams
                : null;
    }

    public String getSodiumUnit() {
        return sodiumUnit;
    }

    private Double scaleFromServing(Double servingVal) {
        if (servingVal == null || servingQuantityGrams == null || servingQuantityGrams <= 0.1) {
            return null;
        }
        return (servingVal * 100.0) / servingQuantityGrams;
    }

    public Double getEnergyKcal100g() {
        if (energyKcal100g != null) return energyKcal100g;
        if (energyKcal != null) return energyKcal;
        if (energyKj100g != null) return energyKj100g / 4.184;
        if (energyKj != null) return energyKj / 4.184;
        if (energy100g != null) {
            // No OFF, 'energy_100g' é padronizado em kJ pela especificação.
            return energy100g / 4.184;
        }

        // Fallback proporcional a partir de porção (serving)
        Double scaledKcal = scaleFromServing(energyKcalServing);
        if (scaledKcal != null) return scaledKcal;
        Double scaledKj = scaleFromServing(energyKjServing);
        if (scaledKj != null) return scaledKj / 4.184;

        // Fallback para campos de alimento preparado
        if (energyKcalPrepared100g != null) return energyKcalPrepared100g;
        if (energyKcalPrepared != null) return energyKcalPrepared;
        if (energyKjPrepared100g != null) return energyKjPrepared100g / 4.184;
        if (energyKjPrepared != null) return energyKjPrepared / 4.184;
        if (energyPrepared100g != null) return energyPrepared100g / 4.184;

        return null;
    }

    public Double getSugars100g() {
        Double s = sugars100g != null ? sugars100g : sugars;
        if (s != null) return s;
        Double scaled = scaleFromServing(sugarsServing);
        if (scaled != null) return scaled;
        if (sugarsPrepared100g != null) return sugarsPrepared100g;
        if (sugarsPrepared != null) return sugarsPrepared;
        Double carbo = getCarbohydrates100g();
        if (carbo != null && carbo <= 0.0001) {
            return 0.0;
        }
        return null;
    }

    public Double getAddedSugars100g() {
        if (addedSugars100g != null) return addedSugars100g;
        if (addedSugars != null) return addedSugars;
        Double scaled = scaleFromServing(addedSugarsServing);
        if (scaled != null) return scaled;
        if (addedSugarsPrepared100g != null) return addedSugarsPrepared100g;
        if (addedSugarsPrepared != null) return addedSugarsPrepared;
        return null;
    }

    public Double getFat100g() {
        if (fat100g != null) return fat100g;
        if (fat != null) return fat;
        Double scaled = scaleFromServing(fatServing);
        if (scaled != null) return scaled;
        if (fatPrepared100g != null) return fatPrepared100g;
        if (fatPrepared != null) return fatPrepared;
        return null;
    }

    public Double getSaturatedFat100g() {
        Double sat = saturatedFat100g != null ? saturatedFat100g : saturatedFat;
        if (sat != null) return sat;
        Double scaled = scaleFromServing(saturatedFatServing);
        if (scaled != null) return scaled;
        if (saturatedFatPrepared100g != null) return saturatedFatPrepared100g;
        if (saturatedFatPrepared != null) return saturatedFatPrepared;
        // Se gordura total é declarada e for 0.0g, gordura saturada é logicamente 0.0g
        Double totalFat = getFat100g();
        if (totalFat != null && totalFat <= 0.0001) {
            return 0.0;
        }
        return null;
    }

    public Double getSodium100g() {
        if (sodium100g != null) return sodium100g;
        if (sodium != null) return sodium;
        Double scaled = scaleFromServing(sodiumServing);
        if (scaled != null) return scaled;
        if (sodiumPrepared100g != null) return sodiumPrepared100g;
        if (sodiumPrepared != null) return sodiumPrepared;
        return null;
    }

    public Double getSalt100g() {
        if (salt100g != null) return salt100g;
        if (salt != null) return salt;
        Double scaled = scaleFromServing(saltServing);
        if (scaled != null) return scaled;
        if (saltPrepared100g != null) return saltPrepared100g;
        if (saltPrepared != null) return saltPrepared;
        return null;
    }

    public Double getProteins100g() {
        if (proteins100g != null) return proteins100g;
        if (proteins != null) return proteins;
        Double scaled = scaleFromServing(proteinsServing);
        if (scaled != null) return scaled;
        if (proteinsPrepared100g != null) return proteinsPrepared100g;
        if (proteinsPrepared != null) return proteinsPrepared;
        return null;
    }

    public Double getFiber100g() {
        if (fiber100g != null) return fiber100g;
        if (fiber != null) return fiber;
        Double scaled = scaleFromServing(fiberServing);
        if (scaled != null) return scaled;
        if (fiberPrepared100g != null) return fiberPrepared100g;
        if (fiberPrepared != null) return fiberPrepared;
        return null;
    }

    public Double getCarbohydrates100g() {
        if (carbohydrates100g != null) return carbohydrates100g;
        if (carbohydrates != null) return carbohydrates;
        Double scaled = scaleFromServing(carbohydratesServing);
        if (scaled != null) return scaled;
        if (carbohydratesPrepared100g != null) return carbohydratesPrepared100g;
        if (carbohydratesPrepared != null) return carbohydratesPrepared;
        return null;
    }

    /**
     * Mescla nutriente por nutriente a partir de outro DTO irmão.
     * Sobrescreve apenas campos que estiverem nulos ou corrompidos neste objeto.
     */
    public void mergeFrom(NutrimentsDto other) {
        if (other == null) return;

        if (this.getEnergyKcal100g() == null) {
            this.energyKcal100g = other.getEnergyKcal100g();
        }
        if (this.getSugars100g() == null) {
            this.sugars100g = other.getSugars100g();
        }
        if (this.getAddedSugars100g() == null) {
            this.addedSugars100g = other.getAddedSugars100g();
        }
        if (this.getFat100g() == null) {
            this.fat100g = other.getFat100g();
        }
        if (this.getSaturatedFat100g() == null) {
            this.saturatedFat100g = other.getSaturatedFat100g();
        }
        if (this.getCarbohydrates100g() == null) {
            this.carbohydrates100g = other.getCarbohydrates100g();
        }
        if (this.getProteins100g() == null) {
            this.proteins100g = other.getProteins100g();
        }
        if (this.getFiber100g() == null) {
            this.fiber100g = other.getFiber100g();
        }

        // Tratamento especial para sódio: se o atual for quase zero espúrio (< 0.0005) e o outro tiver dado real
        Double currentSodium = getSodium100g();
        Double otherSodium = other.getSodium100g();
        if (currentSodium == null) {
            this.sodium100g = otherSodium;
            if (this.sodiumUnit == null) {
                this.sodiumUnit = other.getSodiumUnit();
            }
        } else if (currentSodium < 0.0005 && otherSodium != null && otherSodium >= 0.001) {
            this.sodium100g = otherSodium;
            this.sodiumUnit = other.getSodiumUnit();
        }

        Double currentSalt = getSalt100g();
        Double otherSalt = other.getSalt100g();
        if (currentSalt == null) {
            this.salt100g = otherSalt;
        } else if (currentSalt < 0.0005 && otherSalt != null && otherSalt >= 0.001) {
            this.salt100g = otherSalt;
        }
    }

    /**
     * Retorna if este DTO possui pelo menos um nutriente válido cadastrado.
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

    /**
     * Retorna true se possui os nutrientes para ANVISA E não é um cadastro fantasma de zeros absolutos.
     */
    public boolean hasMeaningfulAnvisaNutrients() {
        if (!hasAnvisaCoreNutrients()) return false;
        Double kcal = getEnergyKcal100g();
        Double sug = getSugars100g();
        Double fat = getFat100g();
        Double sod = getSodium100g();
        return (kcal != null && kcal > 0.1)
                || (sug != null && sug > 0.05)
                || (fat != null && fat > 0.05)
                || (sod != null && sod > 0.001);
    }
}
