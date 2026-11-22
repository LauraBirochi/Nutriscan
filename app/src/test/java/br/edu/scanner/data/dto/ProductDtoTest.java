package br.edu.scanner.data.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

public class ProductDtoTest {

    private final Gson gson = new Gson();

    @Test
    public void isFullyClassifiedRequiresBothNutriScoreAndNova() {
        // Produto com NOVA 4 mas nutriscore unknown não deve ser considerado fully classified
        String jsonPartial = "{\n" +
                "  \"product_name\": \"Ultra Strawberry Dreams\",\n" +
                "  \"quantity\": \"473 ml\",\n" +
                "  \"nutriscore_grade\": \"unknown\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 2.0,\n" +
                "    \"sugars_100g\": 0.0,\n" +
                "    \"fat_100g\": 0.0,\n" +
                "    \"sodium_100g\": 0.05\n" +
                "  }\n" +
                "}";

        ProductDto dtoPartial = gson.fromJson(jsonPartial, ProductDto.class);
        assertFalse("Não deve abortar busca de irmãos se nutriscore for unknown", dtoPartial.isFullyClassified());

        // Produto completo com nutri-score válido
        String jsonFull = "{\n" +
                "  \"product_name\": \"Ultra Strawberry Dreams\",\n" +
                "  \"quantity\": \"473 ml\",\n" +
                "  \"nutriscore_grade\": \"c\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 2.0,\n" +
                "    \"sugars_100g\": 0.0,\n" +
                "    \"fat_100g\": 0.0,\n" +
                "    \"sodium_100g\": 0.05\n" +
                "  }\n" +
                "}";

        ProductDto dtoFull = gson.fromJson(jsonFull, ProductDto.class);
        assertTrue("Produto com ambos e volume deve ser fully classified", dtoFull.isFullyClassified());
    }

    @Test
    public void hasNovaGroupValidation() {
        ProductDto dto1 = gson.fromJson("{\"nova_group\": \"4\"}", ProductDto.class);
        assertTrue(dto1.hasNovaGroup());

        ProductDto dto2 = gson.fromJson("{\"nova_group\": \"4.0\"}", ProductDto.class);
        assertTrue(dto2.hasNovaGroup());

        ProductDto dto3 = gson.fromJson("{\"nova_group\": \"unknown\"}", ProductDto.class);
        assertFalse(dto3.hasNovaGroup());

        ProductDto dto4 = gson.fromJson("{\"nova_group\": \"not-applicable\"}", ProductDto.class);
        assertFalse(dto4.hasNovaGroup());

        ProductDto dto5 = gson.fromJson("{\"nova_group\": \"5\"}", ProductDto.class);
        assertFalse(dto5.hasNovaGroup());
    }

    @Test
    public void mergeFromSiblingCopiesPhysicalContext() {
        ProductDto base = gson.fromJson("{\"product_name\": \"Monster Pipeline Punch\"}", ProductDto.class);
        ProductDto sibling = gson.fromJson("{\n" +
                "  \"quantity\": \"473 ml\",\n" +
                "  \"nutrition_data_per\": \"100ml\",\n" +
                "  \"categories_tags\": [\"en:beverages\", \"en:energy-drinks\"]\n" +
                "}", ProductDto.class);

        base.mergeFromSibling(sibling);

        assertEquals("473 ml", base.getQuantity());
        assertEquals("100ml", base.getNutritionDataPer());
        assertNotNull(base.getCategoriesTags());
        assertEquals(2, base.getCategoriesTags().size());
        assertTrue(base.hasPhysicalContext());
    }

    @Test
    public void imageUrlFallbackAndSanitization() {
        ProductDto smallOnly = gson.fromJson(
                "{\"image_front_small_url\": \"http://images.openfoodfacts.org/test.200.jpg\"}",
                ProductDto.class);
        assertEquals("https://images.openfoodfacts.org/test.200.jpg", smallOnly.getImageUrl());

        ProductDto protocolRelative = gson.fromJson(
                "{\"image_front_url\": \"//images.openfoodfacts.org/front.jpg\"}",
                ProductDto.class);
        assertEquals("https://images.openfoodfacts.org/front.jpg", protocolRelative.getImageUrl());
    }
}
