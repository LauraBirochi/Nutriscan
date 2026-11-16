package br.edu.scanner.data.dto;

import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.*;

public class NutrientLevelsDtoTest {

    private final Gson gson = new Gson();

    @Test
    public void testDeserializationAndHighLevels() {
        String json = "{\n" +
                "  \"fat\": \"low\",\n" +
                "  \"salt\": \"high\",\n" +
                "  \"saturated-fat\": \"moderate\",\n" +
                "  \"sugars\": \"high\"\n" +
                "}";

        NutrientLevelsDto dto = gson.fromJson(json, NutrientLevelsDto.class);

        assertNotNull(dto);
        assertEquals("low", dto.getFat());
        assertEquals("high", dto.getSalt());
        assertEquals("moderate", dto.getSaturatedFat());
        assertEquals("high", dto.getSugars());

        assertTrue(dto.isHighSugar());
        assertTrue(dto.isHighSodium());
        assertFalse(dto.isHighSaturatedFat());
    }

    @Test
    public void testCaseInsensitiveAndWhitespaceTolerance() {
        NutrientLevelsDto dto = new NutrientLevelsDto(" LOW ", " HIGH ", " HIGH ", " HIGH ");

        assertTrue(dto.isHighSugar());
        assertTrue(dto.isHighSaturatedFat());
        assertTrue(dto.isHighSodium());
    }

    @Test
    public void testNullFieldsSafe() {
        NutrientLevelsDto dto = new NutrientLevelsDto(null, null, null, null);

        assertFalse(dto.isHighSugar());
        assertFalse(dto.isHighSaturatedFat());
        assertFalse(dto.isHighSodium());
    }
}

