# 📄 Módulo 03 — Correção no Mapper, Detecção de Líquidos e Saneamento de Unidades (`ProductMapper.java`)

**Arquivo Alvo:** `app/src/main/java/br/edu/scanner/data/mapper/ProductMapper.java`  
**Prioridade:** Alta (P0)  
**Dependências:** `01_CORRECAO_NUTRIMENTOS_DTO.md` e `02_CORRECAO_PRODUTO_DTO.md`  
**Status:** Planejado / Pronto para implementação

---

## 🎯 1. Problemas Identificados no Código Atual

1. **A Bebida é tratada como Alimento Sólido (`checkIfLiquid` nas linhas 128-134):**
   - Atualmente, a detecção por quantidade usa `q.endsWith("ml") || q.endsWith("l")`.
   - Latas de importação ou produtos com dupla rotulagem cadastram strings como:
     - `"473 ml, 16 fl oz"`
     - `"16 fl oz"`
     - `"355 ml can"`
     - `"12 fl. oz (355ml)"`
   - O método `endsWith("ml")` retorna **`false`**.
   - O campo `nutrition_data_per: "100ml"` da API não é verificado.
   - **Impacto Regulatório ANVISA:** O limite de açúcar adicionado para líquidos é $\ge 7,5\text{g}/100\text{ml}$, mas para sólidos é $\ge 15,0\text{g}/100\text{g}$. Quando o Monster Rosa (*Pipeline Punch*, com $\approx 9,0\text{g}$ de açúcar) é classificado como sólido, ele fica abaixo de $15\text{g}$ e o app exibe **ZERO ALERTAS** (*"totalmente nulo de alertas"*).
2. **Exibição de `"Classificação UNKNOWN calculada"` na UI (Linha 41):**
   - O código faz `dto.getNutriscoreGrade().toUpperCase(Locale.ROOT)` sem verificar se o valor é `"unknown"` ou `"not-applicable"`.
   - A entidade de domínio recebe `"UNKNOWN"`, e a tela exibe o card cinza *"Classificação UNKNOWN calculada"*.
3. **Inconsistência de Açúcares Adicionados vs. Totais (Linha 66-67):**
   - Usuários do Open Food Facts frequentemente confundem o valor da porção com o valor por 100g (ex: no código brasileiro `7898938890045`, `sugars_100g = 8.0`, mas `added-sugars_100g = 16.0`).
   - Bioquimicamente e perante a ANVISA, o açúcar adicionado não pode exceder o açúcar total.
4. **Escala Espúria de Sódio (Linha 74-79):**
   - Usuários às vezes preenchem o campo `sodium_100g` diretamente em miligramas (ex: digitam `76` querendo dizer `76mg`). O código multiplica por `1000.0`, resultando em `76.000 mg` de sódio (76g de sal em 100ml!), estourando todos os alertas absurdamente.

---

## 💻 2. Especificação da Alteração

### Métodos Corrigidos:

#### A. `toDomain(ProductDto dto)` Filtrando Classificações Desconhecidas
**Antes (Linhas 41-42):**
```java
String nutriScore = dto.getNutriscoreGrade() != null ? dto.getNutriscoreGrade().toUpperCase(Locale.ROOT) : null;
String novaGroup = dto.getNovaGroup();
```

**Depois:**
```java
String nutriScore = dto.hasNutriScore() ? dto.getNutriscoreGrade().trim().toUpperCase(Locale.ROOT) : null;
String novaGroup = dto.hasNovaGroup() ? normalizeNovaGroup(dto.getNovaGroup()) : null;
```

Onde `normalizeNovaGroup`:
```java
private static String normalizeNovaGroup(String rawNova) {
    if (rawNova == null) return null;
    String clean = rawNova.trim();
    if (clean.endsWith(".0")) {
        return clean.substring(0, clean.indexOf('.'));
    }
    return clean;
}
```

#### B. `checkIfLiquid(ProductDto dto)` Robusto com Regex e `nutrition_data_per`
**Antes (Linhas 99-137):**
*(Ver código no arquivo original — apenas endsWith("ml") e lista restrita de categorias).*

**Depois:**
```java
private static final java.util.regex.Pattern LIQUID_VOLUME_PATTERN =
        java.util.regex.Pattern.compile("(?i).*\\b\\d+(?:[.,]\\d+)?\\s*(ml|l|cl|dl|fl\\.?\\s*oz|oz|litro|litros)\\b.*");

public static boolean checkIfLiquid(ProductDto dto) {
    if (dto == null) return false;

    // 1. Verificação direta da base nutricional declarada na API
    if (dto.getNutritionDataPer() != null) {
        String per = dto.getNutritionDataPer().trim().toLowerCase(Locale.ROOT);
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
```

#### C. `extractNutrientes(NutrimentsDto dto)` com Saneamento de Açúcares e Sódio
**Antes (Linhas 58-94):**
*(Ver código original).*

**Depois:**
```java
public static Nutrientes extractNutrientes(NutrimentsDto dto) {
    if (dto == null) {
        return new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
    }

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

    // Saneamento de Sódio: lida com gramas da API e com erros de usuários que digitaram mg diretamente
    double sodioMg = 0.0;
    if (dto.getSodium100g() != null) {
        double rawSodium = dto.getSodium100g();
        if (rawSodium > 10.0) {
            // Usuário digitou mg diretamente no campo de gramas (ex: 76 para 76mg)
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
            fibras
    );
}
```

---

## 🧪 3. Plano de Testes Unitários

Atualizar `app/src/test/java/br/edu/scanner/ProductMapperTest.java`:
1. **Teste `checkIfLiquidDetectsCompoundVolumes`:**
   - `"473 ml, 16 fl oz"` $\rightarrow$ deve retornar `true`.
   - `"16 fl oz"` $\rightarrow$ deve retornar `true`.
   - `"355ml"` $\rightarrow$ deve retornar `true`.
   - `"1.5 L"` $\rightarrow$ deve retornar `true`.
   - `"150 g"` $\rightarrow$ deve retornar `false`.
2. **Teste `checkIfLiquidDetectsNutritionDataPer`:**
   - `quantity = null`, mas `nutritionDataPer = "100ml"` $\rightarrow$ deve retornar `true`.
3. **Teste `pipelinePunchTriggersHighSugarAlert`:**
   - Produto com volume `"473 ml"`, `sugars_100g = 9.0g`.
   - `toDomain` deve resultar em `ehLiquido = true` e gerar alerta ANVISA `"ALTO EM AÇÚCAR ADICIONADO"`.
4. **Teste `nutriScoreUnknownMappedToNull`:**
   - `nutriscore_grade = "unknown"` $\rightarrow$ `toDomain().getNutriScore()` deve ser `null` (nunca `"UNKNOWN"`).

---

## ✅ 4. Critérios de Aceite
- [ ] Monster Pipeline Punch e energéticos em latas de 473ml/16oz são categorizados como líquidos.
- [ ] O alerta da ANVISA para alto teor de açúcar é ativado corretamente para bebidas com $\ge 7,5\text{g}/100\text{ml}$.
- [ ] Não há renderização da palavra `"UNKNOWN"` como se fosse uma nota válida do Nutri-Score.
