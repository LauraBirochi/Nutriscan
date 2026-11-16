package br.edu.scanner.data.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

public class NutrimentsDtoTest {

    private final Gson gson = new Gson();

    @Test
    public void inferSaturatedFatWhenTotalFatZero() {
        String json = "{\"fat_100g\": 0.0, \"sugars_100g\": 5.0, \"sodium_100g\": 0.02}";
        NutrimentsDto dto = gson.fromJson(json, NutrimentsDto.class);

        assertNotNull(dto);
        assertEquals(0.0, dto.getFat100g(), 0.0001);
        assertNotNull(dto.getSaturatedFat100g());
        assertEquals(0.0, dto.getSaturatedFat100g(), 0.0001);
        assertTrue("Deve possuir tríade ANVISA pois satFat foi inferido de fat=0", dto.hasAnvisaCoreNutrients());
    }

    @Test
    public void energyKjConversionDoesNotMultiplySmallKj() {
        // Bebida diet com 8 kJ/100ml deve ser ~1.91 kcal, não 8 kcal
        String json = "{\"energy_100g\": 8.0}";
        NutrimentsDto dto = gson.fromJson(json, NutrimentsDto.class);

        assertNotNull(dto);
        assertNotNull(dto.getEnergyKcal100g());
        assertEquals(8.0 / 4.184, dto.getEnergyKcal100g(), 0.01);
    }

    @Test
    public void sugarsInferredFromZeroCarbohydrates() {
        String json = "{\"carbohydrates_100g\": 0.0}";
        NutrimentsDto dto = gson.fromJson(json, NutrimentsDto.class);

        assertNotNull(dto);
        assertNotNull(dto.getSugars100g());
        assertEquals(0.0, dto.getSugars100g(), 0.0001);
    }

    @Test
    public void mergeGranularNutriments() {
        // DTO A tem apenas calorias e açúcar
        NutrimentsDto dtoA = gson.fromJson("{\"energy-kcal_100g\": 45.0, \"sugars_100g\": 11.0}", NutrimentsDto.class);
        // DTO B tem sódio e gordura
        NutrimentsDto dtoB = gson.fromJson("{\"fat_100g\": 2.0, \"saturated-fat_100g\": 0.5, \"sodium_100g\": 0.1}", NutrimentsDto.class);

        dtoA.mergeFrom(dtoB);

        assertEquals(45.0, dtoA.getEnergyKcal100g(), 0.001);
        assertEquals(11.0, dtoA.getSugars100g(), 0.001);
        assertEquals(2.0, dtoA.getFat100g(), 0.001);
        assertEquals(0.5, dtoA.getSaturatedFat100g(), 0.001);
        assertEquals(0.1, dtoA.getSodium100g(), 0.001);
        assertTrue(dtoA.hasAnvisaCoreNutrients());
    }

    @Test
    public void rejectGhostAllZeroNutriments() {
        // Cadastro fantasma com zeros absolutos
        String json = "{\"energy-kcal_100g\": 0.0, \"sugars_100g\": 0.0, \"fat_100g\": 0.0, \"saturated-fat_100g\": 0.0, \"sodium_100g\": 0.0}";
        NutrimentsDto dto = gson.fromJson(json, NutrimentsDto.class);

        assertTrue(dto.hasAnvisaCoreNutrients());
        assertFalse("Não deve ser considerado meaningful se todos os nutrientes chave forem zero estrito",
                dto.hasMeaningfulAnvisaNutrients());
    }

    @Test
    public void fallbackToPreparedNutrimentsWhenStandardMissing() {
        // Exemplo Nescau: achocolatado em pó cadastrado com nutrição preparada (_prepared_100g)
        String json = "{"
                + "\"energy-kcal_prepared_100g\": 86.0,"
                + "\"sugars_prepared_100g\": 12.0,"
                + "\"added-sugars_prepared_100g\": 7.0,"
                + "\"fat_prepared_100g\": 2.1,"
                + "\"saturated-fat_prepared_100g\": 1.3,"
                + "\"sodium_prepared_100g\": 0.051,"
                + "\"proteins_prepared_100g\": 3.5,"
                + "\"fiber_prepared_100g\": 0.4,"
                + "\"carbohydrates_prepared_100g\": 13.0"
                + "}";
        NutrimentsDto dto = gson.fromJson(json, NutrimentsDto.class);

        assertNotNull(dto);
        assertTrue("Deve detectar presença de nutrientes via fallback preparado", dto.hasAnyNutrient());
        assertTrue("Deve detectar tríade ANVISA via fallback preparado", dto.hasAnvisaCoreNutrients());
        assertEquals(86.0, dto.getEnergyKcal100g(), 0.001);
        assertEquals(12.0, dto.getSugars100g(), 0.001);
        assertEquals(7.0, dto.getAddedSugars100g(), 0.001);
        assertEquals(2.1, dto.getFat100g(), 0.001);
        assertEquals(1.3, dto.getSaturatedFat100g(), 0.001);
        assertEquals(0.051, dto.getSodium100g(), 0.0001);
        assertEquals(3.5, dto.getProteins100g(), 0.001);
        assertEquals(0.4, dto.getFiber100g(), 0.001);
        assertEquals(13.0, dto.getCarbohydrates100g(), 0.001);
    }

    @Test
    public void servingFallbackScalesNutrientsProportionallyTo100g() {
        String json = "{"
                + "\"energy-kcal_serving\": 120.0,"
                + "\"sugars_serving\": 6.0,"
                + "\"added-sugars_serving\": 5.4,"
                + "\"fat_serving\": 3.0,"
                + "\"saturated-fat_serving\": 1.5,"
                + "\"sodium_serving\": 0.24,"
                + "\"proteins_serving\": 2.4,"
                + "\"fiber_serving\": 0.9,"
                + "\"carbohydrates_serving\": 18.0"
                + "}";
        NutrimentsDto dto = gson.fromJson(json, NutrimentsDto.class);

        assertNotNull(dto);
        // Sem peso de porção informado, não é possível normalizar para 100g
        assertNull(dto.getSugars100g());

        // Porção de 30g => fator 100 / 30 = 3.3333x
        dto.setServingQuantityGrams(30.0);

        assertTrue(dto.hasAnyNutrient());
        assertTrue(dto.hasAnvisaCoreNutrients());
        assertEquals(400.0, dto.getEnergyKcal100g(), 0.01);
        assertEquals(20.0, dto.getSugars100g(), 0.01);
        assertEquals(18.0, dto.getAddedSugars100g(), 0.01);
        assertEquals(10.0, dto.getFat100g(), 0.01);
        assertEquals(5.0, dto.getSaturatedFat100g(), 0.01);
        assertEquals(0.8, dto.getSodium100g(), 0.001);
        assertEquals(8.0, dto.getProteins100g(), 0.01);
        assertEquals(3.0, dto.getFiber100g(), 0.01);
        assertEquals(60.0, dto.getCarbohydrates100g(), 0.01);
    }
}
