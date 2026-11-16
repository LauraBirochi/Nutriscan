# 📄 Módulo 02 — Correção de Completude e Herança de Metadados (`ProductDto.java`)

**Arquivo Alvo:** `app/src/main/java/br/edu/scanner/data/dto/ProductDto.java`  
**Prioridade:** Alta (P0)  
**Dependências:** `01_CORRECAO_NUTRIMENTOS_DTO.md`  
**Status:** Planejado / Pronto para implementação

---

## 🎯 1. Problemas Identificados no Código Atual

1. **Aborto Prematuro da Busca por Irmãos (`isFullyClassified` com `||` na linha 183):**
   - O método atual faz:
     ```java
     return hasValidName() && hasAnvisaNutrients() && (hasNutriScore() || hasNovaGroup());
     ```
   - Quase todas as bebidas ultraprocessadas (como os Monsters rosa) têm `NOVA = 4` preenchido automaticamente por robôs da comunidade, mas frequentemente têm `Nutri-Score = unknown` ou `not-applicable`.
   - Com o operador `||`, o app considera o produto "plenamente classificado" e **cancela a busca por irmãos**, privando o usuário de visualizar o Nutri-Score (que está presente em variantes de outros países).
2. **Validação Frouxa de NOVA (`hasNovaGroup` na linha 173):**
   - `novaGroup != null && !novaGroup.trim().isEmpty()` aceita strings inválidas como `"unknown"`, `"not-applicable"` ou números flutuantes corrompidos (`"0.84535"`).
3. **Perda de Contexto Físico do Produto em `mergeFromSibling` (linhas 189–216):**
   - Quando o app encontra um irmão completo, copia o nome e os nutrientes, mas **esquece de copiar**:
     - `quantity` (ex: `"473 ml"`);
     - `categoriesTags` (ex: `["en:beverages", "en:energy-drinks"]`);
     - `nutrition_data_per` (ex: `"100ml"`).
   - Sem esses campos, o `ProductMapper` não consegue deduzir se o produto é líquido ou sólido, dobrando a tolerância de açúcar da ANVISA e zerando os alertas!
4. **Substituição Tudo-ou-Nada de Nutrientes:**
   - Se o produto original já tem `hasAnvisaNutrients()`, ele ignora completamente os nutrientes do irmão, em vez de mesclar campos faltantes (como sódio ou fibras).

---

## 💻 2. Especificação da Alteração

### Campos Adicionais a Declarar:
```java
@SerializedName("nutrition_data_per")
private String nutritionDataPer;

public String getNutritionDataPer() {
    return nutritionDataPer;
}
```

### Métodos Corrigidos:

#### A. `hasNovaGroup()` com Validação Estrita (1 a 4)
**Antes (Linha 172-174):**
```java
public boolean hasNovaGroup() {
    return novaGroup != null && !novaGroup.trim().isEmpty();
}
```

**Depois:**
```java
public boolean hasNovaGroup() {
    if (novaGroup == null || novaGroup.trim().isEmpty()) return false;
    String clean = novaGroup.trim().toLowerCase(Locale.ROOT);
    if ("unknown".equals(clean) || "not-applicable".equals(clean)) return false;
    // Aceita "1", "2", "3", "4" ou "1.0", "2.0", "3.0", "4.0"
    return clean.matches("^[1-4](\\.0)?$");
}
```

#### B. `isFullyClassified()` Exigindo Classificações e Contexto
**Antes (Linha 182-184):**
```java
public boolean isFullyClassified() {
    return hasValidName() && hasAnvisaNutrients() && (hasNutriScore() || hasNovaGroup());
}
```

**Depois:**
```java
public boolean isFullyClassified() {
    return hasValidName()
            && hasMeaningfulAnvisaNutrients()
            && hasNutriScore()
            && hasNovaGroup()
            && hasPhysicalContext();
}

/**
 * Retorna true se há nutrientes da ANVISA com valores reais (não apenas zeros fantasmas).
 */
public boolean hasMeaningfulAnvisaNutrients() {
    return nutriments != null && nutriments.hasMeaningfulAnvisaNutrients();
}

/**
 * Retorna true se há metadados suficientes para determinar se o produto é líquido ou sólido.
 */
public boolean hasPhysicalContext() {
    boolean hasCat = (categories != null && !categories.trim().isEmpty())
            || (categoriesTags != null && !categoriesTags.isEmpty());
    boolean hasVol = quantity != null && !quantity.trim().isEmpty();
    boolean hasPer = nutritionDataPer != null && !nutritionDataPer.trim().isEmpty();
    return hasCat || hasVol || hasPer;
}
```

#### C. `mergeFromSibling(ProductDto sibling)` Completo e Granular
**Antes (Linhas 189-216):**
*(Ver código no arquivo original — não copiava quantity, categoriesTags e nem fazia merge granular de nutrientes).*

**Depois:**
```java
public void mergeFromSibling(ProductDto sibling) {
    if (sibling == null) return;

    // 1. Nome e Marca
    if (!hasValidName() && sibling.hasValidName()) {
        this.productName = sibling.getProductName();
    }
    if ((this.brands == null || this.brands.trim().isEmpty()) && sibling.getBrands() != null && !sibling.getBrands().isEmpty()) {
        this.brands = sibling.getBrands();
    }

    // 2. Nutrientes Granulares
    if (this.nutriments == null) {
        this.nutriments = sibling.getNutriments();
    } else if (sibling.getNutriments() != null) {
        this.nutriments.mergeFrom(sibling.getNutriments());
    }

    // 3. Classificações Internacionais
    if (!hasNutriScore() && sibling.hasNutriScore()) {
        this.nutriscoreGrade = sibling.getNutriscoreGrade();
    }
    if (!hasNovaGroup() && sibling.hasNovaGroup()) {
        this.novaGroup = sibling.getNovaGroup();
    }

    // 4. Imagem
    if ((this.imageUrl == null || this.imageUrl.trim().isEmpty()) && sibling.getImageUrl() != null) {
        this.imageUrl = sibling.getImageUrl();
    }

    // 5. Contexto Físico (Líquido vs Sólido)
    if ((this.categories == null || this.categories.trim().isEmpty()) && sibling.getCategories() != null) {
        this.categories = sibling.getCategories();
    }
    if ((this.categoriesTags == null || this.categoriesTags.isEmpty()) && sibling.getCategoriesTags() != null) {
        this.categoriesTags = sibling.getCategoriesTags();
    }
    if ((this.quantity == null || this.quantity.trim().isEmpty()) && sibling.getQuantity() != null) {
        this.quantity = sibling.getQuantity();
    }
    if ((this.nutritionDataPer == null || this.nutritionDataPer.trim().isEmpty()) && sibling.getNutritionDataPer() != null) {
        this.nutritionDataPer = sibling.getNutritionDataPer();
    }
}
```

---

## 🧪 3. Plano de Testes Unitários

Criar/expandir teste unitário em `app/src/test/java/br/edu/scanner/data/dto/ProductDtoTest.java`:
1. **Teste `isFullyClassifiedRequiresNutriScoreAndNova`:**
   - Produto com `novaGroup = "4"`, mas `nutriscoreGrade = "unknown"`, deve retornar `isFullyClassified() == false`.
   - Produto com `nutriscoreGrade = "c"` e `novaGroup = "4"`, mas sem categorias/quantidade, deve retornar `false`.
   - Produto completo com ambos e quantidade (`"473 ml"`) deve retornar `true`.
2. **Teste `hasNovaGroupValidation`:**
   - `"not-applicable"` $\rightarrow$ `false`
   - `"unknown"` $\rightarrow$ `false`
   - `"4.0"` $\rightarrow$ `true`
   - `"4"` $\rightarrow$ `true`
   - `"5"` $\rightarrow$ `false`
3. **Teste `mergeFromSiblingCopiesPhysicalContext`:**
   - Irmão A sem `quantity` e sem `categoriesTags`.
   - Irmão B com `quantity = "500 ml"` e `categoriesTags = ["en:energy-drinks"]`.
   - Executar `A.mergeFromSibling(B)`.
   - Verificar se `A.getQuantity().equals("500 ml")` e `A.getCategoriesTags().contains("en:energy-drinks")`.

---

## ✅ 4. Critérios de Aceite
- [ ] DTO não considera produtos com `Nutri-Score: unknown` como totalmente classificados.
- [ ] Dados de volume e tags de categorias são preservados durante a mesclagem de variantes.
- [ ] O aplicativo não interrompe a busca complementar precocemente.
