package br.edu.scanner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.data.dto.ProductResponseDto;
import br.edu.scanner.data.mapper.ProductMapper;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.model.TipoAlerta;

public class ProductMapperTest {

    private final Gson gson = new Gson();

    @Test
    public void testParseAndMapSolidProductWithAnvisaAlerts() {
        String json = "{\n" +
                "  \"status\": 1,\n" +
                "  \"code\": \"8480000101365\",\n" +
                "  \"product\": {\n" +
                "    \"code\": \"8480000101365\",\n" +
                "    \"product_name\": \"Biscoito Recheado Chocolate\",\n" +
                "    \"brands\": \"Hacendado\",\n" +
                "    \"categories\": \"Snacks, Biscoitos\",\n" +
                "    \"nutriscore_grade\": \"e\",\n" +
                "    \"nova_group\": \"4\",\n" +
                "    \"quantity\": \"200g\",\n" +
                "    \"nutriments\": {\n" +
                "      \"energy-kcal_100g\": 480.0,\n" +
                "      \"sugars_100g\": 32.0,\n" +
                "      \"added-sugars_100g\": 30.0,\n" +
                "      \"fat_100g\": 20.0,\n" +
                "      \"saturated-fat_100g\": 8.5,\n" +
                "      \"sodium_100g\": 0.65,\n" +
                "      \"proteins_100g\": 6.0,\n" +
                "      \"fiber_100g\": 2.5\n" +
                "    }\n" +
                "  }\n" +
                "}";

        ProductResponseDto response = gson.fromJson(json, ProductResponseDto.class);
        assertTrue(response.isFound());
        assertEquals("8480000101365", response.getCode());

        Produto produto = ProductMapper.toDomain(response.getProduct());
        assertNotNull(produto);
        assertEquals("8480000101365", produto.getEan());
        assertEquals("Biscoito Recheado Chocolate", produto.getNome());
        assertEquals("Hacendado", produto.getMarca());
        assertEquals("E", produto.getNutriScore());
        assertEquals("4", produto.getNovaGroup());
        assertFalse(produto.isLiquido());

        Nutrientes nut = produto.getNutrientes();
        assertNotNull(nut);
        assertEquals(480.0, nut.getValorEnergeticoKcal(), 0.001);
        assertEquals(30.0, nut.getAcucaresAdicionadosG(), 0.001);
        assertEquals(8.5, nut.getGordurasSaturadasG(), 0.001);
        assertEquals(650.0, nut.getSodioMg(), 0.001); // 0.65g * 1000 = 650mg

        // Alertas ANVISA para sólidos:
        // Açúcar >= 15g (30g) -> ALERTA
        // Gordura Saturada >= 6g (8.5g) -> ALERTA
        // Sódio >= 600mg (650mg) -> ALERTA
        assertTrue(produto.possuiAlertasAnvisa());
        assertEquals(3, produto.getAlertas().size());
        assertTrue(produto.getAlertas().stream().anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO));
        assertTrue(produto.getAlertas().stream().anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_GORDURA_SATURADA));
        assertTrue(produto.getAlertas().stream().anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_SODIO));
    }

    @Test
    public void testParseAndMapLiquidProduct() {
        String json = "{\n" +
                "  \"status\": 1,\n" +
                "  \"code\": \"7894900011517\",\n" +
                "  \"product\": {\n" +
                "    \"code\": \"7894900011517\",\n" +
                "    \"product_name\": \"Refrigerante de Cola\",\n" +
                "    \"brands\": \"Coca-Cola\",\n" +
                "    \"categories\": \"Bebidas, Refrigerantes\",\n" +
                "    \"categories_tags\": [\"en:beverages\", \"en:sodas\"],\n" +
                "    \"quantity\": \"350ml\",\n" +
                "    \"nutriments\": {\n" +
                "      \"energy-kcal_100g\": 42.0,\n" +
                "      \"sugars_100g\": 10.5,\n" +
                "      \"fat_100g\": 0.0,\n" +
                "      \"saturated-fat_100g\": 0.0,\n" +
                "      \"sodium_100g\": 0.01,\n" +
                "      \"proteins_100g\": 0.0\n" +
                "    }\n" +
                "  }\n" +
                "}";

        ProductResponseDto response = gson.fromJson(json, ProductResponseDto.class);
        assertTrue(response.isFound());

        Produto produto = ProductMapper.toDomain(response.getProduct());
        assertNotNull(produto);
        assertTrue(produto.isLiquido());

        // Para líquidos, limite de açúcar é 7.5g (10.5g >= 7.5g) -> Deve ter ALTO_EM_ACUCAR_ADICIONADO
        assertTrue(produto.possuiAlertasAnvisa());
        assertEquals(1, produto.getAlertas().size());
        assertEquals(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, produto.getAlertas().get(0).getTipo());
    }

    @Test
    public void testProductNotFoundResponse() {
        String json = "{\n" +
                "  \"status\": 0,\n" +
                "  \"status_verbose\": \"product not found\",\n" +
                "  \"code\": \"0000000000000\"\n" +
                "}";

        ProductResponseDto response = gson.fromJson(json, ProductResponseDto.class);
        assertFalse(response.isFound());
        assertNull(response.getProduct());
    }

    @Test
    public void testCheckIfLiquidDetectsCompoundVolumes() {
        ProductDto dto1 = gson.fromJson("{\"quantity\": \"473 ml, 16 fl oz\"}", ProductDto.class);
        assertTrue("Deve detectar '473 ml, 16 fl oz' como líquido", ProductMapper.checkIfLiquid(dto1));

        ProductDto dto2 = gson.fromJson("{\"quantity\": \"16 fl oz\"}", ProductDto.class);
        assertTrue("Deve detectar '16 fl oz' como líquido", ProductMapper.checkIfLiquid(dto2));

        ProductDto dto3 = gson.fromJson("{\"quantity\": \"355ml\"}", ProductDto.class);
        assertTrue("Deve detectar '355ml' como líquido", ProductMapper.checkIfLiquid(dto3));

        ProductDto dto4 = gson.fromJson("{\"quantity\": \"1.5 L\"}", ProductDto.class);
        assertTrue("Deve detectar '1.5 L' como líquido", ProductMapper.checkIfLiquid(dto4));

        ProductDto dto5 = gson.fromJson("{\"quantity\": \"150 g\"}", ProductDto.class);
        assertFalse("Não deve detectar '150 g' como líquido", ProductMapper.checkIfLiquid(dto5));
    }

    @Test
    public void testCheckIfLiquidDetectsNutritionDataPer() {
        ProductDto dto = gson.fromJson("{\"nutrition_data_per\": \"100ml\"}", ProductDto.class);
        assertTrue("nutrition_data_per: 100ml deve indicar líquido", ProductMapper.checkIfLiquid(dto));
    }

    @Test
    public void testPipelinePunchTriggersHighSugarAlert() {
        // Monster Pipeline Punch (Rosa): 473ml com 9.0g açúcar/100ml
        // Como é líquido, 9.0g >= 7.5g -> deve disparar ALTO EM AÇÚCAR ADICIONADO
        String json = "{\n" +
                "  \"code\": \"9342866000772\",\n" +
                "  \"product_name\": \"Monster Pipeline Punch\",\n" +
                "  \"brands\": \"Monster Energy\",\n" +
                "  \"quantity\": \"473 ml, 16 fl oz\",\n" +
                "  \"nutriscore_grade\": \"e\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 38.5,\n" +
                "    \"sugars_100g\": 9.0,\n" +
                "    \"fat_100g\": 0.0,\n" +
                "    \"sodium_100g\": 0.016\n" +
                "  }\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        assertTrue("Monster Pipeline Punch deve ser identificado como líquido", produto.isLiquido());
        assertEquals(0.0, produto.getNutrientes().getGordurasSaturadasG(), 0.001); // inferido de fat=0
        assertTrue("Deve possuir alerta da ANVISA para açúcar", produto.possuiAlertasAnvisa());
        assertEquals(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, produto.getAlertas().get(0).getTipo());
        assertEquals("E", produto.getNutriScore());
    }

    @Test
    public void testNutriScoreUnknownMappedToNull() {
        String json = "{\n" +
                "  \"code\": \"12345678\",\n" +
                "  \"product_name\": \"Teste Desconhecido\",\n" +
                "  \"nutriscore_grade\": \"unknown\"\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);
        assertNotNull(produto);
        assertNull("Nutri-Score 'unknown' deve ser mapeado para null", produto.getNutriScore());
    }

    @Test
    public void testMonsterUltraDietDrinkShowsNoAlerts() {
        // Monster Ultra Strawberry Dreams: Zero Açúcar, 2 kcal, 55mg sódio
        String json = "{\n" +
                "  \"code\": \"0070847891857\",\n" +
                "  \"product_name\": \"Monster Energy Ultra Strawberry Dreams\",\n" +
                "  \"brands\": \"Monster\",\n" +
                "  \"quantity\": \"473 ml\",\n" +
                "  \"nutriscore_grade\": \"c\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 2.11,\n" +
                "    \"sugars_100g\": 0.0,\n" +
                "    \"fat_100g\": 0.0,\n" +
                "    \"sodium_100g\": 0.055\n" +
                "  }\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        assertTrue(produto.isLiquido());
        assertTrue(produto.hasDadosNutricionais());
        assertFalse("Monster Ultra não deve ter alertas de lupa da ANVISA", produto.possuiAlertasAnvisa());
        assertEquals("C", produto.getNutriScore());
        assertEquals("4", produto.getNovaGroup());
    }

    @Test
    public void testIndustrialCakeWithNutrientLevelsHighSugarTriggersAnvisaAlertEvenWithNullNutriments() {
        // Simula o caso real de bolos/doces industriais onde a API OFF tem nutrient_levels="high",
        // mas nutriments numéricos omitem sugars_100g ou added-sugars_100g.
        String json = "{\n" +
                "  \"code\": \"7896002303804\",\n" +
                "  \"product_name\": \"Bolinho Ana Maria Baunilha com Chocolate\",\n" +
                "  \"brands\": \"Bimbo\",\n" +
                "  \"image_nutrition_url\": \"https://images.openfoodfacts.org/images/products/789/600/230/3804/nutrition_pt.7.400.jpg\",\n" +
                "  \"nutrient_levels\": {\n" +
                "    \"fat\": \"moderate\",\n" +
                "    \"salt\": \"low\",\n" +
                "    \"saturated-fat\": \"high\",\n" +
                "    \"sugars\": \"high\"\n" +
                "  },\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 380.0\n" +
                "  }\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        assertEquals("https://images.openfoodfacts.org/images/products/789/600/230/3804/nutrition_pt.7.400.jpg", produto.getImageNutritionUrl());
        assertFalse("Açúcar não foi informado numericamente", produto.getNutrientes().isAcucaresInformados());

        // Solução 2: O guardrail deve garantir a presença dos alertas de Açúcar e Gordura Saturada
        assertTrue("Produto com nutrient_levels high deve possuir alertas da ANVISA", produto.possuiAlertasAnvisa());
        assertTrue(produto.getAlertas().stream().anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO));
        assertTrue(produto.getAlertas().stream().anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_GORDURA_SATURADA));
    }

    @Test
    public void testNutrientLevelsHighSodiumTriggersAnvisaAlertWhenSodiumMissing() {
        String json = "{\n" +
                "  \"code\": \"7891234567890\",\n" +
                "  \"product_name\": \"Salgadinho Super Salgado\",\n" +
                "  \"nutrient_levels\": {\n" +
                "    \"salt\": \"high\"\n" +
                "  },\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 450.0\n" +
                "  }\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        assertTrue(produto.possuiAlertasAnvisa());
        assertTrue(produto.getAlertas().stream().anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_SODIO));
    }

    @Test
    public void testNoDuplicateAlertsWhenBothNumericalAndNutrientLevelsAreHigh() {
        String json = "{\n" +
                "  \"code\": \"7891234567891\",\n" +
                "  \"product_name\": \"Biscoito Recheado Doce\",\n" +
                "  \"nutrient_levels\": {\n" +
                "    \"sugars\": \"high\"\n" +
                "  },\n" +
                "  \"nutriments\": {\n" +
                "    \"sugars_100g\": 35.0\n" +
                "  }\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        long sugarAlertCount = produto.getAlertas().stream()
                .filter(a -> a.getTipo() == TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO)
                .count();
        assertEquals("Não deve duplicar alertas de açúcar", 1, sugarAlertCount);
    }

    @Test
    public void testPreparedNutrimentsMappingLikeNescau() {
        String json = "{\n" +
                "  \"code\": \"7891000379691\",\n" +
                "  \"product_name\": \"Achocolatado em Pó Nescau\",\n" +
                "  \"brands\": \"Nestlé\",\n" +
                "  \"categories\": \"Achocolatados, Bebidas\",\n" +
                "  \"nutrition_data_prepared\": \"on\",\n" +
                "  \"nutrition_data_prepared_per\": \"100ml\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_prepared_100g\": 86.0,\n" +
                "    \"sugars_prepared_100g\": 12.0,\n" +
                "    \"added-sugars_prepared_100g\": 7.0,\n" +
                "    \"fat_prepared_100g\": 2.1,\n" +
                "    \"saturated-fat_prepared_100g\": 1.3,\n" +
                "    \"sodium_prepared_100g\": 0.051,\n" +
                "    \"proteins_prepared_100g\": 3.5,\n" +
                "    \"fiber_prepared_100g\": 0.4,\n" +
                "    \"carbohydrates_prepared_100g\": 13.0\n" +
                "  }\n" +
                "}";

        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        assertEquals("7891000379691", produto.getEan());
        assertEquals("Achocolatado em Pó Nescau", produto.getNome());
        assertTrue("Deve detectar que é líquido pelo nutrition_data_prepared_per ou categorias", produto.isLiquido());

        Nutrientes nut = produto.getNutrientes();
        assertNotNull(nut);
        assertTrue(nut.isTabelaNutricionalPresente());
        assertEquals(86.0, nut.getValorEnergeticoKcal(), 0.001);
        assertEquals(12.0, nut.getAcucaresTotaisG(), 0.001);
        assertEquals(7.0, nut.getAcucaresAdicionadosG(), 0.001);
        assertEquals(2.1, nut.getGordurasTotaisG(), 0.001);
        assertEquals(1.3, nut.getGordurasSaturadasG(), 0.001);
        assertEquals(51.0, nut.getSodioMg(), 0.1);
        assertEquals(3.5, nut.getProteinasG(), 0.001);
        assertEquals(0.4, nut.getFibrasG(), 0.001);

        // Como líquido: açúcar adicionado 7.0 < 7.5; satFat 1.3 < 3.0; sódio 51 < 300 -> 0 alertas
        assertFalse("Nescau preparado não ultrapassa os limites da ANVISA", produto.possuiAlertasAnvisa());
    }

    @Test
    public void testServingOnlyProductScalesAndTriggersAnvisaAlerts() {
        String json = "{\n" +
                "  \"code\": \"7891000999001\",\n" +
                "  \"product_name\": \"Biscoito Recheado Teste\",\n" +
                "  \"serving_size\": \"30 g\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_serving\": 140.0,\n" +
                "    \"sugars_serving\": 9.0,\n" +
                "    \"added-sugars_serving\": 9.0,\n" +
                "    \"fat_serving\": 6.0,\n" +
                "    \"saturated-fat_serving\": 1.2,\n" +
                "    \"sodium_serving\": 0.21\n" +
                "  }\n" +
                "}";
        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        Nutrientes nut = produto.getNutrientes();
        assertNotNull(nut);
        assertTrue(nut.isTabelaNutricionalPresente());
        assertTrue(nut.isAvaliacaoAnvisaCompleta());
        // Porção de 30g: açúcar adicionado 9g -> 30g/100g (>= 15g); sódio 0.21g -> 700mg/100g (>= 600mg)
        assertEquals(30.0, nut.getAcucaresAdicionadosG(), 0.01);
        assertEquals(4.0, nut.getGordurasSaturadasG(), 0.01);
        assertEquals(700.0, nut.getSodioMg(), 0.5);

        assertTrue(produto.possuiAlertasAnvisa());
        boolean hasSugarAlert = produto.getAlertas().stream()
                .anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO);
        boolean hasSodiumAlert = produto.getAlertas().stream()
                .anyMatch(a -> a.getTipo() == TipoAlerta.ALTO_EM_SODIO);
        assertTrue("Deve gerar alerta de açúcar adicionado após conversão de porção", hasSugarAlert);
        assertTrue("Deve gerar alerta de sódio após conversão de porção", hasSodiumAlert);
    }

    @Test
    public void testPartialTableTracksIncompleteAnvisaAssessment() {
        String json = "{\n" +
                "  \"code\": \"7891000999002\",\n" +
                "  \"product_name\": \"Biscoito Sem Tríade Completa\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 420.0,\n" +
                "    \"carbohydrates_100g\": 65.0\n" +
                "  }\n" +
                "}";
        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        Nutrientes nut = produto.getNutrientes();
        assertNotNull(nut);
        assertTrue(nut.isTabelaNutricionalPresente());
        assertFalse(nut.isAcucaresInformados());
        assertFalse(nut.isGordurasSaturadasInformadas());
        assertFalse(nut.isSodioInformado());
        assertFalse("Tabela apenas com calorias e carboidratos não pode marcar avaliação ANVISA completa",
                nut.isAvaliacaoAnvisaCompleta());
        assertFalse(produto.possuiAlertasAnvisa());
    }

    @Test
    public void testSodiumUnitMgPreservedWithoutMatchingSalt() {
        String json = "{\n" +
                "  \"code\": \"7891000999003\",\n" +
                "  \"product_name\": \"Bebida Zero Baixo Sódio\",\n" +
                "  \"quantity\": \"200 ml\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 5.0,\n" +
                "    \"sugars_100g\": 0.0,\n" +
                "    \"fat_100g\": 0.0,\n" +
                "    \"sodium_100g\": 1.5,\n" +
                "    \"sodium_unit\": \"mg\"\n" +
                "  }\n" +
                "}";
        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        Nutrientes nut = produto.getNutrientes();
        assertEquals(1.5, nut.getSodioMg(), 0.01);
        assertFalse(produto.possuiAlertasAnvisa());
    }

    @Test
    public void testIngredientsTextMappingAndLanguagePriority() {
        // Prioriza ingredients_text_pt sobre ingredients_text genérico
        String jsonPt = "{\n" +
                "  \"code\": \"7891000100103\",\n" +
                "  \"product_name\": \"Biscoito\",\n" +
                "  \"ingredients_text\": \"Wheat flour, sugar, vegetable oil\",\n" +
                "  \"ingredients_text_pt\": \"Farinha de trigo, açúcar, óleo vegetal\"\n" +
                "}";
        ProductDto dtoPt = gson.fromJson(jsonPt, ProductDto.class);
        Produto produtoPt = ProductMapper.toDomain(dtoPt);
        assertNotNull(produtoPt);
        assertTrue(produtoPt.hasIngredientes());
        assertEquals("Farinha de trigo, açúcar, óleo vegetal", produtoPt.getIngredientes());

        // Fallback para ingredients_text se ingredients_text_pt estiver ausente
        String jsonEn = "{\n" +
                "  \"code\": \"7891000100103\",\n" +
                "  \"product_name\": \"Biscoito Importado\",\n" +
                "  \"ingredients_text\": \"Wheat flour, sugar, salt\"\n" +
                "}";
        ProductDto dtoEn = gson.fromJson(jsonEn, ProductDto.class);
        Produto produtoEn = ProductMapper.toDomain(dtoEn);
        assertNotNull(produtoEn);
        assertTrue(produtoEn.hasIngredientes());
        assertEquals("Wheat flour, sugar, salt", produtoEn.getIngredientes());

        // Produto sem ingredientes
        String jsonEmpty = "{\n" +
                "  \"code\": \"7891000100103\",\n" +
                "  \"product_name\": \"Produto sem Ingredientes\"\n" +
                "}";
        ProductDto dtoEmpty = gson.fromJson(jsonEmpty, ProductDto.class);
        Produto produtoEmpty = ProductMapper.toDomain(dtoEmpty);
        assertNotNull(produtoEmpty);
        assertFalse(produtoEmpty.hasIngredientes());
        assertNull(produtoEmpty.getIngredientes());
    }

    @Test
    public void testMissingCaloriesAndTotalFatFlagsAreDistinguishedFromZero() {
        String json = "{\n" +
                "  \"code\": \"7891000555666\",\n" +
                "  \"product_name\": \"Produto Parcial\",\n" +
                "  \"nutriments\": {\n" +
                "    \"sugars_100g\": 12.0\n" +
                "  }\n" +
                "}";
        ProductDto dto = gson.fromJson(json, ProductDto.class);
        Produto produto = ProductMapper.toDomain(dto);

        assertNotNull(produto);
        Nutrientes nut = produto.getNutrientes();
        assertTrue(nut.isAcucaresInformados());
        assertFalse("Calorias omitidas devem ser false para UI exibir 'Não informada'", nut.isCaloriasInformadas());
        assertFalse("Gorduras totais omitidas devem ser false para UI exibir 'Não informada'", nut.isGordurasTotaisInformadas());
        assertFalse(nut.isSodioInformado());
    }
}
