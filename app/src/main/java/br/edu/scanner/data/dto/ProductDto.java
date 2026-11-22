package br.edu.scanner.data.dto;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DTO para o objeto de produto retornado pelo Open Food Facts.
 */
public class ProductDto {

    private static final Pattern SERVING_SIZE_PATTERN =
            Pattern.compile("(?i)(\\d+(?:[.,]\\d+)?)\\s*(g|ml|gr|gramas?|mililitros?)\\b");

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

    @SerializedName("image_front_small_url")
    private String imageFrontSmallUrl;

    @SerializedName("image_nutrition_url")
    private String imageNutritionUrl;

    @SerializedName("nutrient_levels")
    private NutrientLevelsDto nutrientLevels;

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

    @SerializedName("nutrition_data_per")
    private String nutritionDataPer;

    @SerializedName("nutrition_data_prepared_per")
    private String nutritionDataPreparedPer;

    @SerializedName("serving_quantity")
    private Double servingQuantity;

    @SerializedName("serving_size")
    private String servingSize;

    @SerializedName("ingredients_text")
    private String ingredientsText;

    @SerializedName("ingredients_text_pt")
    private String ingredientsTextPt;

    @SerializedName("ingredients_text_es")
    private String ingredientsTextEs;

    @SerializedName("ingredients_text_en")
    private String ingredientsTextEn;

    public String getNutritionDataPer() {
        return nutritionDataPer;
    }

    public String getNutritionDataPreparedPer() {
        return nutritionDataPreparedPer;
    }

    public Double getResolvedServingQuantity() {
        if (servingQuantity != null && servingQuantity > 0.1) {
            return servingQuantity;
        }
        if (servingSize != null && !servingSize.trim().isEmpty()) {
            Matcher m = SERVING_SIZE_PATTERN.matcher(servingSize);
            if (m.find()) {
                try {
                    double val = Double.parseDouble(m.group(1).replace(',', '.'));
                    if (val > 0.1) {
                        return val;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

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

    public List<String> getBrandsTags() {
        return brandsTags;
    }

    public String getImageUrl() {
        String url = (imageFrontUrl != null && !imageFrontUrl.trim().isEmpty())
                ? imageFrontUrl
                : ((imageUrl != null && !imageUrl.trim().isEmpty()) ? imageUrl : imageFrontSmallUrl);
        return sanitizeImageUrl(url);
    }

    public String getImageNutritionUrl() {
        return sanitizeImageUrl(imageNutritionUrl);
    }

    private static String sanitizeImageUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        String clean = url.trim();
        if (clean.startsWith("//")) {
            return "https:" + clean;
        }
        if (clean.startsWith("http://")) {
            return "https://" + clean.substring(7);
        }
        return clean;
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

    public NutrientLevelsDto getNutrientLevels() {
        return nutrientLevels;
    }

    public NutrimentsDto getNutriments() {
        if (nutriments != null) {
            nutriments.setServingQuantityGrams(getResolvedServingQuantity());
        }
        return nutriments;
    }

    public boolean hasValidNutrients() {
        NutrimentsDto nut = getNutriments();
        return nut != null && nut.hasAnyNutrient();
    }

    public boolean hasNutriScore() {
        if (nutriscoreGrade == null) return false;
        String clean = nutriscoreGrade.trim().toLowerCase(Locale.ROOT);
        return clean.length() == 1 && clean.charAt(0) >= 'a' && clean.charAt(0) <= 'e';
    }

    public boolean hasNovaGroup() {
        if (novaGroup == null || novaGroup.trim().isEmpty()) return false;
        String clean = novaGroup.trim().toLowerCase(Locale.ROOT);
        if ("unknown".equals(clean) || "not-applicable".equals(clean)) return false;
        // Aceita "1", "2", "3", "4" ou "1.0", "2.0", "3.0", "4.0"
        return clean.matches("^[1-4](\\.0)?$");
    }

    public String getIngredientsText() {
        return ingredientsText;
    }

    public String getIngredientsTextPt() {
        return ingredientsTextPt;
    }

    public String getIngredientsTextEs() {
        return ingredientsTextEs;
    }

    public String getIngredientsTextEn() {
        return ingredientsTextEn;
    }

    public String getResolvedIngredientsText() {
        if (ingredientsTextPt != null && !ingredientsTextPt.trim().isEmpty()) {
            return ingredientsTextPt.trim();
        }
        if (ingredientsText != null && !ingredientsText.trim().isEmpty()) {
            return ingredientsText.trim();
        }
        if (ingredientsTextEs != null && !ingredientsTextEs.trim().isEmpty()) {
            return ingredientsTextEs.trim();
        }
        if (ingredientsTextEn != null && !ingredientsTextEn.trim().isEmpty()) {
            return ingredientsTextEn.trim();
        }
        return null;
    }

    public boolean hasIngredients() {
        return getResolvedIngredientsText() != null;
    }

    /**
     * Retorna se o produto está plenamente classificado:
     * 1. Possui nome válido;
     * 2. Possui nutrientes com substância para ANVISA (não apenas zeros fantasmas);
     * 3. Possui Nutri-Score válido;
     * 4. Possui NOVA group válido (1..4);
     * 5. Possui contexto físico (volume, categorias ou base nutricional).
     */
    public boolean isFullyClassified() {
        return hasValidName()
                && hasMeaningfulAnvisaNutrients()
                && hasNutriScore()
                && hasNovaGroup()
                && hasPhysicalContext();
    }

    /**
     * Retorna true se os dados essenciais para a rotulagem frontal (nome e nutrientes ANVISA) já estão disponíveis.
     * Evita acionar buscas textuais lentas (/cgi/search.pl) quando falta apenas classificação complementar.
     */
    public boolean hasCriticalData() {
        return hasValidName() && hasMeaningfulAnvisaNutrients();
    }

    /**
     * Retorna true se há nutrientes da ANVISA com valores reais (não apenas zeros fantasmas).
     */
    public boolean hasMeaningfulAnvisaNutrients() {
        NutrimentsDto nut = getNutriments();
        return nut != null && nut.hasMeaningfulAnvisaNutrients();
    }

    /**
     * Retorna true se há metadados suficientes para determinar se o produto é líquido ou sólido.
     */
    public boolean hasPhysicalContext() {
        boolean hasCat = (categories != null && !categories.trim().isEmpty())
                || (categoriesTags != null && !categoriesTags.isEmpty());
        boolean hasVol = quantity != null && !quantity.trim().isEmpty();
        boolean hasPer = (nutritionDataPer != null && !nutritionDataPer.trim().isEmpty())
                || (nutritionDataPreparedPer != null && !nutritionDataPreparedPer.trim().isEmpty());
        return hasCat || hasVol || hasPer;
    }

    /**
     * Mescla dados nutricionais, metadados e de classificação a partir de um registro irmão mais completo.
     */
    public void mergeFromSibling(ProductDto sibling) {
        if (sibling == null) return;

        // 1. Nome e Marca
        if (!hasValidName() && sibling.hasValidName()) {
            this.productName = sibling.getProductName();
        }
        if ((this.brands == null || this.brands.trim().isEmpty()) && sibling.getBrands() != null && !sibling.getBrands().isEmpty()) {
            this.brands = sibling.getBrands();
        }

        // 2. Nutrientes Granulares (preservando contexto de porção de ambos os DTOs)
        NutrimentsDto baseNutriments = this.getNutriments();
        NutrimentsDto siblingNutriments = sibling.getNutriments();
        if (baseNutriments == null) {
            this.nutriments = siblingNutriments;
        } else if (siblingNutriments != null) {
            baseNutriments.mergeFrom(siblingNutriments);
        }

        // 3. Classificações Internacionais
        if (!hasNutriScore() && sibling.hasNutriScore()) {
            this.nutriscoreGrade = sibling.getNutriscoreGrade();
        }
        if (!hasNovaGroup() && sibling.hasNovaGroup()) {
            this.novaGroup = sibling.getNovaGroup();
        }

        // 4. Imagem
        if ((this.imageUrl == null || this.imageUrl.trim().isEmpty()) && sibling.getImageUrl() != null) {
            this.imageUrl = sibling.getImageUrl();
        }
        if ((this.imageNutritionUrl == null || this.imageNutritionUrl.trim().isEmpty()) && sibling.getImageNutritionUrl() != null) {
            this.imageNutritionUrl = sibling.getImageNutritionUrl();
        }
        if (this.nutrientLevels == null && sibling.getNutrientLevels() != null) {
            this.nutrientLevels = sibling.getNutrientLevels();
        }

        // 5. Contexto Físico (Líquido vs Sólido) e Porção
        if ((this.categories == null || this.categories.trim().isEmpty()) && sibling.getCategories() != null) {
            this.categories = sibling.getCategories();
        }
        if ((this.categoriesTags == null || this.categoriesTags.isEmpty()) && sibling.getCategoriesTags() != null) {
            this.categoriesTags = sibling.getCategoriesTags();
        }
        if ((this.quantity == null || this.quantity.trim().isEmpty()) && sibling.getQuantity() != null) {
            this.quantity = sibling.getQuantity();
        }
        if ((this.nutritionDataPer == null || this.nutritionDataPer.trim().isEmpty()) && sibling.getNutritionDataPer() != null) {
            this.nutritionDataPer = sibling.getNutritionDataPer();
        }
        if ((this.nutritionDataPreparedPer == null || this.nutritionDataPreparedPer.trim().isEmpty())
                && sibling.getNutritionDataPreparedPer() != null) {
            this.nutritionDataPreparedPer = sibling.getNutritionDataPreparedPer();
        }
        if ((this.servingQuantity == null || this.servingQuantity <= 0.1) && sibling.servingQuantity != null) {
            this.servingQuantity = sibling.servingQuantity;
        }
        if ((this.servingSize == null || this.servingSize.trim().isEmpty()) && sibling.servingSize != null) {
            this.servingSize = sibling.servingSize;
        }

        // 6. Ingredientes
        if (!hasIngredients() && sibling.hasIngredients()) {
            this.ingredientsText = sibling.getResolvedIngredientsText();
        }
    }
}
