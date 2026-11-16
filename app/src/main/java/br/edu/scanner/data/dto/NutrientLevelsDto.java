package br.edu.scanner.data.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

/**
 * DTO para os níveis nutricionais padronizados (nutrient_levels)
 * calculados pelo Open Food Facts ("low", "moderate", "high").
 */
public class NutrientLevelsDto implements Serializable {

    @SerializedName("fat")
    private String fat;

    @SerializedName("salt")
    private String salt;

    @SerializedName("saturated-fat")
    private String saturatedFat;

    @SerializedName("sugars")
    private String sugars;

    public NutrientLevelsDto() {
    }

    public NutrientLevelsDto(String fat, String salt, String saturatedFat, String sugars) {
        this.fat = fat;
        this.salt = salt;
        this.saturatedFat = saturatedFat;
        this.sugars = sugars;
    }

    public String getFat() {
        return fat;
    }

    public String getSalt() {
        return salt;
    }

    public String getSaturatedFat() {
        return saturatedFat;
    }

    public String getSugars() {
        return sugars;
    }

    public boolean isHighSugar() {
        return isHigh(sugars);
    }

    public boolean isHighSaturatedFat() {
        return isHigh(saturatedFat);
    }

    public boolean isHighSodium() {
        return isHigh(salt);
    }

    public boolean isHighFat() {
        return isHigh(fat);
    }

    private boolean isHigh(String level) {
        return level != null && "high".equalsIgnoreCase(level.trim());
    }

    public boolean hasAnyLevel() {
        return fat != null || salt != null || saturatedFat != null || sugars != null;
    }
}

