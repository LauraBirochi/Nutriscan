package br.edu.scanner;

import org.junit.Test;
import static org.junit.Assert.*;

import br.edu.scanner.analysis.NutritionOcrParser;
import br.edu.scanner.model.Nutrientes;

public class NutritionOcrParserTest {

    @Test
    public void testParseStandardNutritionLabel() {
        String mockLabel = "INFORMAÇÃO NUTRICIONAL\n" +
                "Porção de 200ml\n" +
                "Valor energético: 85 kcal\n" +
                "Carboidratos: 21g\n" +
                "Açúcares totais: 19g\n" +
                "Açúcares adicionados: 16g\n" +
                "Gorduras totais: 0g\n" +
                "Gorduras saturadas: 0,0g\n" +
                "Sódio: 45mg\n" +
                "Proteínas: 0g\n" +
                "Fibra alimentar: 0g";

        Nutrientes nut = NutritionOcrParser.parse(mockLabel);

        assertEquals(85.0, nut.getValorEnergeticoKcal(), 0.01);
        assertEquals(19.0, nut.getAcucaresTotaisG(), 0.01);
        assertEquals(16.0, nut.getAcucaresAdicionadosG(), 0.01);
        assertEquals(0.0, nut.getGordurasTotaisG(), 0.01);
        assertEquals(0.0, nut.getGordurasSaturadasG(), 0.01);
        assertEquals(45.0, nut.getSodioMg(), 0.01);
    }

    @Test
    public void testParseEnglishNutritionLabel() {
        String mockLabel = "Nutrition Facts\n" +
                "Energy 11 kcal\n" +
                "Total Fat 0g\n" +
                "Saturated fat 0g\n" +
                "Total Sugars 0g\n" +
                "Protein 0g\n" +
                "Salt 0.15g";

        Nutrientes nut = NutritionOcrParser.parse(mockLabel);

        assertEquals(11.0, nut.getValorEnergeticoKcal(), 0.01);
        assertEquals(0.0, nut.getAcucaresTotaisG(), 0.01);
        assertEquals(0.0, nut.getGordurasSaturadasG(), 0.01);
        // 0.15g sal / 2.5 = 0.06g sódio = 60mg
        assertEquals(60.0, nut.getSodioMg(), 0.1);
    }
}
