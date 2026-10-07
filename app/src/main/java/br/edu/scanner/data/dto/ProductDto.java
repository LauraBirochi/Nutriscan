package br.edu.scanner.data.dto;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * DTO para o objeto de produto retornado pelo Open Food Facts.
 */
public class ProductDto {

    @SerializedName("code")
    private String code;

    @SerializedName("product_name")
    private String productName;

    @SerializedName("product_name_pt")
    private String productNamePt;

    @SerializedName("product_name_en")
    private String productNameEn;

    @SerializedName("product_name_es")
    private String productNameEs;

    @SerializedName("generic_name")
    private String genericName;

    @SerializedName("generic_name_pt")
    private String genericNamePt;

    @SerializedName("generic_name_en")
    private String genericNameEn;

    @SerializedName("brands")
    private String brands;

    @SerializedName("brands_tags")
    private List<String> brandsTags;

    @SerializedName("image_url")
    private String imageUrl;

    @SerializedName("image_front_url")
    private String imageFrontUrl;

    @SerializedName("categories")
    private String categories;

    @SerializedName("categories_tags")
    private List<String> categoriesTags;

    @SerializedName("nutriscore_grade")
    private String nutriscoreGrade;

    @SerializedName("nova_group")
    private String novaGroup;

    @SerializedName("quantity")
    private String quantity;

    @SerializedName("nutriments")
    private NutrimentsDto nutriments;

    public String getCode() {
        return code;
    }

    public boolean hasValidName() {
        return (productNamePt != null && !productNamePt.trim().isEmpty())
                || (productName != null && !productName.trim().isEmpty())
                || (productNameEn != null && !productNameEn.trim().isEmpty())
                || (productNameEs != null && !productNameEs.trim().isEmpty())
                || (genericNamePt != null && !genericNamePt.trim().isEmpty())
                || (genericName != null && !genericName.trim().isEmpty())
                || (genericNameEn != null && !genericNameEn.trim().isEmpty());
    }

    public String getProductName() {
        if (productNamePt != null && !productNamePt.trim().isEmpty()) {
            return productNamePt.trim();
        }
        if (productName != null && !productName.trim().isEmpty()) {
            return productName.trim();
        }
        if (productNameEn != null && !productNameEn.trim().isEmpty()) {
            return productNameEn.trim();
        }
        if (productNameEs != null && !productNameEs.trim().isEmpty()) {
            return productNameEs.trim();
        }
        if (genericNamePt != null && !genericNamePt.trim().isEmpty()) {
            return genericNamePt.trim();
        }
        if (genericName != null && !genericName.trim().isEmpty()) {
            return genericName.trim();
        }
        if (genericNameEn != null && !genericNameEn.trim().isEmpty()) {
            return genericNameEn.trim();
        }
        return "Produto sem nome cadastrado";
    }

    public String getBrands() {
        if (brands != null && !brands.trim().isEmpty()) {
            return brands.trim();
        }
        if (brandsTags != null && !brandsTags.isEmpty()) {
            String first = brandsTags.get(0);
            return first.replace("-", " ");
        }
        return "";
    }

    public String getImageUrl() {
        if (imageFrontUrl != null && !imageFrontUrl.trim().isEmpty()) {
            return imageFrontUrl;
        }
        return imageUrl;
    }

    public String getCategories() {
        if (categories != null && !categories.trim().isEmpty()) {
            return categories.trim();
        }
        if (categoriesTags != null && !categoriesTags.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String tag : categoriesTags) {
                String clean = tag.replace("en:", "").replace("pt:", "").replace("-", " ");
                if (sb.length() > 0) sb.append(", ");
                sb.append(clean);
            }
            return sb.toString();
        }
        return "";
    }

    public List<String> getCategoriesTags() {
        return categoriesTags;
    }

    public String getNutriscoreGrade() {
        return nutriscoreGrade;
    }

    public String getNovaGroup() {
        return novaGroup;
    }

    public String getQuantity() {
        return quantity;
    }

    public NutrimentsDto getNutriments() {
        return nutriments;
    }

    public boolean hasValidNutrients() {
        return nutriments != null && nutriments.hasAnyNutrient();
    }

    public boolean hasAnvisaNutrients() {
        return nutriments != null && nutriments.hasAnvisaCoreNutrients();
    }

    public boolean hasNutriScore() {
        return nutriscoreGrade != null
                && !"unknown".equalsIgnoreCase(nutriscoreGrade)
                && !"not-applicable".equalsIgnoreCase(nutriscoreGrade);
    }

    public boolean hasNovaGroup() {
        return novaGroup != null && !novaGroup.trim().isEmpty();
    }

    /**
     * Retorna se o produto está plenamente classificado:
     * 1. Possui nome válido;
     * 2. Possui a tríade de nutrientes essenciais para a ANVISA (açúcar, gordura saturada e sódio);
     * 3. Possui pelo menos uma classificação global (Nutri-Score ou NOVA).
     */
    public boolean isFullyClassified() {
        return hasValidName() && hasAnvisaNutrients() && (hasNutriScore() || hasNovaGroup());
    }

    /**
     * Mescla dados nutricionais e de classificação a partir de um registro irmão mais completo.
     */
    public void mergeFromSibling(ProductDto sibling) {
        if (sibling == null) return;

        if (!hasValidName() && sibling.hasValidName()) {
            this.productName = sibling.getProductName();
        }
        if ((this.brands == null || this.brands.trim().isEmpty()) && sibling.getBrands() != null && !sibling.getBrands().isEmpty()) {
            this.brands = sibling.getBrands();
        }
        // Se este produto não tiver os nutrientes da ANVISA e o irmão tiver, herda a tabela
        if (!hasAnvisaNutrients() && sibling.hasAnvisaNutrients()) {
            this.nutriments = sibling.getNutriments();
        } else if (!hasValidNutrients() && sibling.hasValidNutrients()) {
            this.nutriments = sibling.getNutriments();
        }
        if (!hasNutriScore() && sibling.hasNutriScore()) {
            this.nutriscoreGrade = sibling.getNutriscoreGrade();
        }
        if (!hasNovaGroup() && sibling.hasNovaGroup()) {
            this.novaGroup = sibling.getNovaGroup();
        }
        if ((this.imageUrl == null || this.imageUrl.trim().isEmpty()) && sibling.getImageUrl() != null) {
            this.imageUrl = sibling.getImageUrl();
        }
        if ((this.categories == null || this.categories.trim().isEmpty()) && sibling.getCategories() != null) {
            this.categories = sibling.getCategories();
        }
    }
}
