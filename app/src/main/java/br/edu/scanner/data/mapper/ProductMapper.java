package br.edu.scanner.data.mapper;

import java.util.List;
import java.util.Locale;

import br.edu.scanner.data.dto.NutrimentsDto;
import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.domain.ClassificacaoAnvisa;
import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;

/**
 * Responsável por mapear e transformar os DTOs do Open Food Facts
 * para as entidades puras de domínio da aplicação.
 */
public final class ProductMapper {

    private ProductMapper() {
        // Utilitário estático
    }

    /**
     * Converte um ProductDto da API em um Produto de domínio,
     * calculando automaticamente os alertas regulatórios da ANVISA.
     */
    public static Produto toDomain(ProductDto dto) {
        if (dto == null) {
            return null;
        }

        boolean ehLiquido = checkIfLiquid(dto);
        Nutrientes nutrientes = extractNutrientes(dto.getNutriments());
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nutrientes, ehLiquido);

        String ean = dto.getCode() != null ? dto.getCode() : "";
        String nome = dto.getProductName();
        String marca = dto.getBrands();
        String imageUrl = dto.getImageUrl();
        String categoria = dto.getCategories();
        String nutriScore = dto.getNutriscoreGrade() != null ? dto.getNutriscoreGrade().toUpperCase(Locale.ROOT) : null;
        String novaGroup = dto.getNovaGroup();

        return new Produto(
                ean,
                nome,
                marca,
                imageUrl,
                categoria,
                nutriScore,
                novaGroup,
                ehLiquido,
                nutrientes,
                alertas
        );
    }

    public static Nutrientes extractNutrientes(NutrimentsDto dto) {
        if (dto == null) {
            return new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        }

        double kcal = dto.getEnergyKcal100g() != null ? dto.getEnergyKcal100g() : 0.0;
        double acucaresTotais = dto.getSugars100g() != null ? dto.getSugars100g() : 0.0;
        
        // Se a API não tiver o campo específico de açúcares adicionados, usamos o total de açúcares como referência
        double acucaresAdicionados = dto.getAddedSugars100g() != null ? dto.getAddedSugars100g() : acucaresTotais;
        
        double gordurasTotais = dto.getFat100g() != null ? dto.getFat100g() : 0.0;
        double gordurasSaturadas = dto.getSaturatedFat100g() != null ? dto.getSaturatedFat100g() : 0.0;

        // Open Food Facts retorna sódio e sal em gramas por 100g; convertemos para mg
        double sodioMg = 0.0;
        if (dto.getSodium100g() != null) {
            sodioMg = dto.getSodium100g() * 1000.0;
        } else if (dto.getSalt100g() != null) {
            // Relação regulatória padrão: sal = sódio * 2.5
            sodioMg = (dto.getSalt100g() / 2.5) * 1000.0;
        }

        double proteinas = dto.getProteins100g() != null ? dto.getProteins100g() : 0.0;
        double fibras = dto.getFiber100g() != null ? dto.getFiber100g() : 0.0;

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

    /**
     * Avalia se o produto é classificado como líquido através de tags de categoria ou quantidade.
     */
    public static boolean checkIfLiquid(ProductDto dto) {
        if (dto == null) return false;

        // Verifica tags de categorias
        if (dto.getCategoriesTags() != null) {
            for (String tag : dto.getCategoriesTags()) {
                String lower = tag.toLowerCase(Locale.ROOT);
                if (lower.contains("beverage") || lower.contains("drink") ||
                        lower.contains("boisson") || lower.contains("bebida") ||
                        lower.contains("suco") || lower.contains("refrigerante") ||
                        lower.contains("leite") || lower.contains("milk") ||
                        lower.contains("water") || lower.contains("agua") ||
                        lower.contains("água") || lower.contains("cha") || lower.contains("chá")) {
                    return true;
                }
            }
        }

        // Verifica texto de categorias
        if (dto.getCategories() != null) {
            String lower = dto.getCategories().toLowerCase(Locale.ROOT);
            if (lower.contains("bebida") || lower.contains("suco") ||
                    lower.contains("refrigerante") || lower.contains("beverage") ||
                    lower.contains("drink") || lower.contains("água") || lower.contains("leite")) {
                return true;
            }
        }

        // Verifica formato da quantidade (ex: "350 ml", "1 L", "500ml", "1l")
        if (dto.getQuantity() != null) {
            String q = dto.getQuantity().trim().toLowerCase(Locale.ROOT);
            if (q.endsWith("ml") || q.endsWith("cl") || q.endsWith("dl") ||
                    q.endsWith("l") || q.endsWith("litro") || q.endsWith("litros")) {
                return true;
            }
        }

        return false;
    }
}
