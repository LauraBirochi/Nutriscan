package br.edu.scanner.analysis;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.edu.scanner.model.Nutrientes;

/**
 * Parser inteligente para extração de nutrientes a partir do texto de tabelas nutricionais
 * reconhecido pelo Google ML Kit Text Recognition.
 */
public class NutritionOcrParser {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:[,.]\\d+)?)");

    /**
     * Analisa o texto bruto de uma tabela nutricional e extrai os valores para a entidade {@link Nutrientes}.
     *
     * @param ocrText Texto completo reconhecido na imagem.
     * @return Objeto Nutrientes preenchido.
     */
    public static Nutrientes parse(String ocrText) {
        if (ocrText == null || ocrText.trim().isEmpty()) {
            return new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        }

        double kcal = 0.0;
        double acucaresTotais = 0.0;
        double acucaresAdicionados = 0.0;
        double gordurasTotais = 0.0;
        double gordurasSaturadas = 0.0;
        double sodioMg = 0.0;
        double proteinas = 0.0;
        double fibras = 0.0;

        String[] lines = ocrText.toLowerCase().split("\\r?\\n");

        for (String line : lines) {
            String clean = line.replace(":", " ").replace("-", " ").trim();

            if (matchesKeyword(clean, "energ", "calor", "kcal") && kcal == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) kcal = val;
            } else if (matchesKeyword(clean, "açúcar", "acucar", "sugar")) {
                if (matchesKeyword(clean, "adicionad", "added") && acucaresAdicionados == 0.0) {
                    Double val = extractNumber(clean);
                    if (val != null) acucaresAdicionados = val;
                } else if (acucaresTotais == 0.0) {
                    Double val = extractNumber(clean);
                    if (val != null) acucaresTotais = val;
                }
            } else if (matchesKeyword(clean, "saturad", "sat fat") && gordurasSaturadas == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) gordurasSaturadas = val;
            } else if (matchesKeyword(clean, "gordura", "fat", "lipíd", "lipid") && !matchesKeyword(clean, "trans", "mono", "poli") && gordurasTotais == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) gordurasTotais = val;
            } else if (matchesKeyword(clean, "sódio", "sodio", "sodium") && sodioMg == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) {
                    // Se o rótulo indicar gramas (g) em vez de miligramas (mg), converte para mg
                    if (clean.contains(" g") && !clean.contains("mg")) {
                        sodioMg = val * 1000.0;
                    } else {
                        sodioMg = val;
                    }
                }
            } else if (matchesKeyword(clean, "sal", "salt") && sodioMg == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) {
                    // Sal para sódio (sal / 2.5)
                    sodioMg = (val / 2.5) * 1000.0;
                }
            } else if (matchesKeyword(clean, "proteín", "protein") && proteinas == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) proteinas = val;
            } else if (matchesKeyword(clean, "fibra", "fiber") && fibras == 0.0) {
                Double val = extractNumber(clean);
                if (val != null) fibras = val;
            }
        }

        // Se açúcar adicionado não foi encontrado explicitamente, assume o total de açúcares
        if (acucaresAdicionados == 0.0 && acucaresTotais > 0.0) {
            acucaresAdicionados = acucaresTotais;
        }

        return new Nutrientes(
                kcal,
                acucaresTotais,
                acucaresAdicionados,
                gordurasTotais,
                gordurasSaturadas,
                sodioMg,
                proteinas,
                fibras
        );
    }

    private static boolean matchesKeyword(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    private static Double extractNumber(String text) {
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        Double lastNumber = null;
        // Pega o último número da linha (normalmente o valor da porção ou 100g)
        while (matcher.find()) {
            String numStr = matcher.group(1).replace(",", ".");
            try {
                lastNumber = Double.parseDouble(numStr);
            } catch (NumberFormatException ignored) {}
        }
        return lastNumber;
    }
}
