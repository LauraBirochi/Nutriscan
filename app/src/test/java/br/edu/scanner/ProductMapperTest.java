package br.edu.scanner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

import java.util.Collections;

import br.edu.scanner.data.dto.NutrimentsDto;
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
}
