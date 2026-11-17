package br.edu.scanner.data.mapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import br.edu.scanner.data.dto.NutrientLevelsDto;
import br.edu.scanner.data.dto.NutrimentsDto;
import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.domain.ClassificacaoAnvisa;
import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.model.TipoAlerta;

/**
 * Responsável por mapear e transformar os DTOs do Open Food Facts
 * para as entidades puras de domínio da aplicação.
 */
public final class ProductMapper {

    private static final Pattern LIQUID_VOLUME_PATTERN =
            Pattern.compile("(?i).*\\b\\d+(?:[.,]\\d+)?\\s*(ml|l|cl|dl|fl\\.?\\s*oz|oz|litro|litros)\\b.*");

    private ProductMapper() {
        // Utilitário estático
    }

    /**
     * Converte um ProductDto da API em um Produto de domínio,
     * calculando automaticamente os alertas regulatórios da ANVISA
     * e aplicando os guardrails de segurança derivados de nutrient_levels.
     */
    public static Produto toDomain(ProductDto dto) {
        if (dto == null) {
            return null;
        }

        boolean ehLiquido = checkIfLiquid(dto);
        Nutrientes nutrientes = extractNutrientes(dto.getNutriments());
        List<Alerta> alertasCalculados = ClassificacaoAnvisa.classificar(nutrientes, ehLiquido);
        List<Alerta> alertas = aplicarGuardrailNutrientLevels(alertasCalculados, dto.getNutrientLevels());

        String ean = dto.getCode() != null ? dto.getCode() : "";
        String nome = dto.getProductName();
        String marca = dto.getBrands();
        String imageUrl = dto.getImageUrl();
        String imageNutritionUrl = dto.getImageNutritionUrl();
        String categoria = dto.getCategories();
        String nutriScore = dto.hasNutriScore() ? dto.getNutriscoreGrade().trim().toUpperCase(Locale.ROOT) : null;
        String novaGroup = dto.hasNovaGroup() ? normalizeNovaGroup(dto.getNovaGroup()) : null;
        String ingredientes = dto.getResolvedIngredientsText();

        return new Produto(
                ean,
                nome,
                marca,
                imageUrl,
                imageNutritionUrl,
                categoria,
                nutriScore,
                novaGroup,
                ehLiquido,
                nutrientes,
                alertas,
                ingredientes
        );
    }

    /**
     * Guardrail de proteção imediata (Solução 2):
     * Se o catálogo Open Food Facts classificar o nutriente como "high" em nutrient_levels,
     * mas a tabela numérica omitir ou zerar indevidamente o nutriente, injeta o alerta correspondente
     * da ANVISA para impedir falsos negativos regulatórios.
     */
    public static List<Alerta> aplicarGuardrailNutrientLevels(List<Alerta> alertasOriginais, NutrientLevelsDto levels) {
        if (levels == null) {
            return alertasOriginais != null ? alertasOriginais : Collections.emptyList();
        }

        List<Alerta> resultado = new ArrayList<>(alertasOriginais != null ? alertasOriginais : Collections.emptyList());

        boolean temAlertaAcucar = false;
        boolean temAlertaGordura = false;
        boolean temAlertaSodio = false;

        for (Alerta a : resultado) {
            if (a.getTipo() == TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO) temAlertaAcucar = true;
            if (a.getTipo() == TipoAlerta.ALTO_EM_GORDURA_SATURADA) temAlertaGordura = true;
            if (a.getTipo() == TipoAlerta.ALTO_EM_SODIO) temAlertaSodio = true;
        }

        if (!temAlertaAcucar && levels.isHighSugar()) {
            resultado.add(new Alerta(
                    TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO,
                    "Identificado alto em açúcares no catálogo de nutrientes"
            ));
        }

        if (!temAlertaGordura && levels.isHighSaturatedFat()) {
            resultado.add(new Alerta(
                    TipoAlerta.ALTO_EM_GORDURA_SATURADA,
                    "Identificado alto em gorduras saturadas no catálogo de nutrientes"
            ));
        }

        if (!temAlertaSodio && levels.isHighSodium()) {
            resultado.add(new Alerta(
                    TipoAlerta.ALTO_EM_SODIO,
                    "Identificado alto em sódio no catálogo de nutrientes"
            ));
        }

        return Collections.unmodifiableList(resultado);
    }

    private static String normalizeNovaGroup(String rawNova) {
        if (rawNova == null) return null;
        String clean = rawNova.trim();
        if (clean.endsWith(".0")) {
            return clean.substring(0, clean.indexOf('.'));
        }
        return clean;
    }

    public static Nutrientes extractNutrientes(NutrimentsDto dto) {
        if (dto == null) {
            return new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, false);
        }

        boolean presente = dto.hasAnyNutrient();
        boolean acucaresInformados = (dto.getSugars100g() != null || dto.getAddedSugars100g() != null);
        boolean gordurasSaturadasInformadas = (dto.getSaturatedFat100g() != null);
        boolean sodioInformado = (dto.getSodium100g() != null || dto.getSalt100g() != null);
        boolean caloriasInformadas = (dto.getEnergyKcal100g() != null);
        boolean gordurasTotaisInformadas = (dto.getFat100g() != null);

        double kcal = dto.getEnergyKcal100g() != null ? Math.max(0.0, dto.getEnergyKcal100g()) : 0.0;
        double acucaresTotais = dto.getSugars100g() != null ? Math.max(0.0, dto.getSugars100g()) : 0.0;

        // Saneamento de Açúcar Adicionado: nunca pode exceder o açúcar total
        double acucaresAdicionados;
        if (dto.getAddedSugars100g() != null) {
            acucaresAdicionados = Math.max(0.0, dto.getAddedSugars100g());
            if (acucaresTotais > 0 && acucaresAdicionados > acucaresTotais) {
                // Corrige cadastros da API onde colocaram o açúcar da porção no campo de açúcar adicionado
                acucaresAdicionados = acucaresTotais;
            }
        } else {
            acucaresAdicionados = acucaresTotais;
        }

        double gordurasTotais = dto.getFat100g() != null ? Math.max(0.0, dto.getFat100g()) : 0.0;
        double gordurasSaturadas = dto.getSaturatedFat100g() != null ? Math.max(0.0, dto.getSaturatedFat100g()) : 0.0;
        if (gordurasSaturadas > gordurasTotais && gordurasTotais > 0) {
            gordurasSaturadas = gordurasTotais;
        }

        // Saneamento de Sódio: lida com gramas da API, unidade explícita 'mg' e anomalias de escala
        double sodioMg = 0.0;
        if (dto.getSodium100g() != null) {
            double rawSodium = dto.getSodium100g();
            if (rawSodium > 10.0) {
                // Usuário digitou mg diretamente no campo de gramas (ex: 76 para 76mg)
                sodioMg = rawSodium;
            } else if ("mg".equalsIgnoreCase(dto.getSodiumUnit()) && rawSodium >= 1.0 && !isSodiumConsistentInGrams(rawSodium, dto.getSalt100g())) {
                // Unidade declarada explicitamente como mg sem correspondência em gramas com o sal
                sodioMg = rawSodium;
            } else if (rawSodium > 0 && rawSodium < 0.000001 && dto.getSalt100g() != null) {
                // Valor corrompido em escala minúscula (ex: 5.88E-8); usar sal como referência
                sodioMg = (dto.getSalt100g() / 2.5) * 1000.0;
            } else {
                sodioMg = Math.max(0.0, rawSodium * 1000.0);
            }
        } else if (dto.getSalt100g() != null) {
            sodioMg = Math.max(0.0, (dto.getSalt100g() / 2.5) * 1000.0);
        }

        double proteinas = dto.getProteins100g() != null ? Math.max(0.0, dto.getProteins100g()) : 0.0;
        double fibras = dto.getFiber100g() != null ? Math.max(0.0, dto.getFiber100g()) : 0.0;

        return new Nutrientes(
                kcal,
                acucaresTotais,
                acucaresAdicionados,
                gordurasTotais,
                gordurasSaturadas,
                sodioMg,
                proteinas,
                fibras,
                presente,
                acucaresInformados,
                gordurasSaturadasInformadas,
                sodioInformado,
                caloriasInformadas,
                gordurasTotaisInformadas
        );
    }

    private static boolean isSodiumConsistentInGrams(double rawSodium, Double salt100g) {
        if (salt100g == null || salt100g <= 0.0) {
            return false;
        }
        double expectedGramsFromSalt = salt100g / 2.5;
        double diffAsGrams = Math.abs(rawSodium - expectedGramsFromSalt);
        double diffAsMg = Math.abs((rawSodium / 1000.0) - expectedGramsFromSalt);
        return diffAsGrams < diffAsMg;
    }

    /**
     * Avalia se o produto é classificado como líquido através de base nutricional, tags de categoria,
     * categorias em texto livre, palavras-chave no nome ou regex de quantidade.
     */
    public static boolean checkIfLiquid(ProductDto dto) {
        if (dto == null) return false;

        // 1. Verificação direta da base nutricional declarada na API (padrão ou preparada)
        if (dto.getNutritionDataPer() != null) {
            String per = dto.getNutritionDataPer().trim().toLowerCase(Locale.ROOT);
            if (per.contains("ml") || per.contains("100ml") || per.contains("cl") || per.contains("dl")) {
                return true;
            }
        }
        if (dto.getNutritionDataPreparedPer() != null) {
            String per = dto.getNutritionDataPreparedPer().trim().toLowerCase(Locale.ROOT);
            if (per.contains("ml") || per.contains("100ml") || per.contains("cl") || per.contains("dl")) {
                return true;
            }
        }

        // 2. Verificação de tags padronizadas de categorias da API
        if (dto.getCategoriesTags() != null) {
            for (String tag : dto.getCategoriesTags()) {
                String lower = tag.toLowerCase(Locale.ROOT);
                if (isLiquidKeyword(lower)) {
                    return true;
                }
            }
        }

        // 3. Verificação do texto livre de categorias
        if (dto.getCategories() != null) {
            String lower = dto.getCategories().toLowerCase(Locale.ROOT);
            if (isLiquidKeyword(lower)) {
                return true;
            }
        }

        // 4. Verificação no nome do produto (ex: "Monster Energy Drink", "Refrigerante Cola")
        if (dto.getProductName() != null) {
            String lower = dto.getProductName().toLowerCase(Locale.ROOT);
            if (lower.contains("energy drink") || lower.contains("energético") || lower.contains("energetico")
                    || lower.contains("refrigerante") || lower.contains("soda") || lower.contains("juice")
                    || lower.contains("suco") || lower.contains("cerveja") || lower.contains("beer")) {
                return true;
            }
        }

        // 5. Verificação da embalagem/quantidade com Regex (suporta "473 ml, 16 fl oz", "16 oz", etc.)
        if (dto.getQuantity() != null) {
            String q = dto.getQuantity().trim().toLowerCase(Locale.ROOT);
            if (LIQUID_VOLUME_PATTERN.matcher(q).matches()) {
                return true;
            }
        }

        return false;
    }

    private static boolean isLiquidKeyword(String text) {
        return text.contains("beverage") || text.contains("drink") || text.contains("boisson")
                || text.contains("bebida") || text.contains("suco") || text.contains("juice")
                || text.contains("refrigerante") || text.contains("soda") || text.contains("refresco")
                || text.contains("néctar") || text.contains("nectar") || text.contains("leite")
                || text.contains("milk") || text.contains("water") || text.contains("agua")
                || text.contains("água") || text.contains("cha") || text.contains("chá")
                || text.contains("tea") || text.contains("coffee") || text.contains("café")
                || text.contains("cafe") || text.contains("isotônico") || text.contains("isotonico")
                || text.contains("cerveja") || text.contains("beer") || text.contains("vinho")
                || text.contains("wine") || text.contains("energetico") || text.contains("energy-drink")
                || text.contains("energy-drinks");
    }
}
