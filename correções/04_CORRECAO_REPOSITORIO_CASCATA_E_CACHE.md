# 📄 Módulo 04 — Correção no Repositório, Ranking de Variantes e Proteção de Cache (`ProductRepositoryImpl.java` & `OpenFoodFactsApi.java`)

**Arquivos Alvo:**
- `app/src/main/java/br/edu/scanner/data/api/OpenFoodFactsApi.java`
- `app/src/main/java/br/edu/scanner/data/repository/ProductRepositoryImpl.java`  
**Prioridade:** Alta (P0)  
**Dependências:** `01_CORRECAO_NUTRIMENTOS_DTO.md`, `02_CORRECAO_PRODUTO_DTO.md` e `03_CORRECAO_MAPPER_E_DETECCAO_LIQUIDOS.md`  
**Status:** Planejado / Pronto para implementação

---

## 🎯 1. Problemas Identificados no Código Atual

1. **Janela de Busca Estreita (`page_size = 5` na linha 212):**
   - Marcas mundiais como Monster, Coca-Cola e Nestlé possuem de 15 a 40 cadastros por linha de produto no catálogo do Open Food Facts.
   - Limitando a 5 resultados, o endpoint frequentemente retorna rascunhos ou cadastros incompletos feitos recentemente por usuários, deixando de fora a variante canônica perfeita.
2. **Ausência de Filtro de Variantes Semânticas (Risco de Mistura de Sabores/Zero vs. Açúcar):**
   - Ao buscar por `"Monster Energy Ultra Strawberry Dream"`, a busca textual da API retorna também o *"Monster Energy Tradicional"* (que tem 11g de açúcar por 100ml) e o *"Monster Pipeline Punch"*.
   - Sem validar se os termos diferenciadores (`"ultra"`, `"strawberry"`, `"zero"`, `"punch"`) batem, o app pode herdar a tabela nutricional com muito açúcar para um produto diet, ou vice-versa.
3. **Loop com `break` Ingênuo e Sem Ranking por Pontuação (Linhas 228–244):**
   - O algoritmo atual seleciona o primeiro item que retornar `isFullyClassified()`.
   - Se o primeiro irmão tiver apenas `NOVA: 4` e dados parciais, ele é selecionado e a busca para, mesmo existindo um irmão mais adiante com foto, volume, Nutri-Score A/B/C/D/E e tabela 100% preenchida.
4. **Campos Faltantes em `REQUEST_FIELDS` (Linhas 33–36):**
   - Faltam campos essenciais no payload solicitado: `nutrition_data_per`, `serving_size`, `carbohydrates_100g`, `energy-kj_100g`.
5. **Poluição do `MEMORY_CACHE` com Produtos Degradados (Linhas 290–307):**
   - Quando a cascata falha por instabilidade de rede ou erro HTTP 503 na API de busca, `deliverSuccess` armazena o produto incompleto no `MEMORY_CACHE` (L1).
   - Releituras subsequentes do mesmo código de barras devolvem instantaneamente a versão quebrada do cache, sem nunca tentar buscar novamente na rede.
6. **Falta de Checagem de Cancelamento em `searchCall`:**
   - Se o usuário sair da tela ou cancelar a leitura, a resposta da cascata ainda tenta entregar o resultado ao callback de uma Activity destruída.

---

## 💻 2. Especificação da Alteração

### A. Atualização de `REQUEST_FIELDS` (`ProductRepositoryImpl.java`)
**Antes (Linhas 33-36):**
```java
private static final String REQUEST_FIELDS =
        "code,product_name,brands,image_url,categories,categories_tags,quantity,nutriscore_grade,nova_group,nutriments";
```

**Depois:**
```java
private static final String REQUEST_FIELDS =
        "code,product_name,brands,image_url,categories,categories_tags,quantity,nutrition_data_per,serving_size,nutriscore_grade,nova_group,nutriments";
```

### B. Atualização da Interface Retrofit (`OpenFoodFactsApi.java`)
Garantir suporte a busca textual com `page_size` ampliado para **25** itens.

### C. Algoritmo de Compatibilidade Semântica de Irmãos
Criar método `isCompatibleSibling(ProductDto base, ProductDto candidate)`:
```java
/**
 * Verifica se o irmão candidato realmente pertence à mesma variante do produto base.
 * Evita misturar sabores diferentes (ex: Mango Loco vs Pipeline Punch) ou versões
 * com açúcar e zero açúcar (ex: Monster Tradicional vs Monster Ultra).
 */
private boolean isCompatibleSibling(ProductDto base, ProductDto candidate) {
    if (base == null || candidate == null) return false;
    String baseName = normalizeText(base.getProductName());
    String candName = normalizeText(candidate.getProductName());
    if (baseName.isEmpty() || candName.isEmpty()) return false;

    // Palavras-chave críticas que NUNCA podem divergir entre base e irmão
    String[] criticalTokens = {
            "zero", "diet", "light", "sugar free", "sem acucar",
            "ultra", "pipeline", "mango", "loco", "punch", "strawberry",
            "watermelon", "gold", "paradise", "violet", "rosa", "mule",
            "rehab", "hydro", "assault", "khaos", "pacific"
    };

    for (String token : criticalTokens) {
        boolean baseHas = baseName.contains(token);
        boolean candHas = candName.contains(token);
        if (baseHas != candHas) {
            // Divergência em token crítico: descarta este candidato
            return false;
        }
    }

    return true;
}

private String normalizeText(String input) {
    if (input == null) return "";
    String normalized = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD);
    normalized = normalized.replaceAll("\\p{M}", ""); // Remove acentos
    normalized = normalized.toLowerCase(Locale.ROOT);
    // Remove pontuações e plurais comuns
    normalized = normalized.replaceAll("[^a-z0-9\\s]", " ");
    return normalized.replaceAll("\\s+", " ").trim();
}
```

### D. Sistema de Pontuação de Qualidade (Completeness Score)
```java
/**
 * Calcula uma pontuação de completude e qualidade para ordenar os irmãos da API.
 */
private int scoreProductCompleteness(ProductDto dto) {
    if (dto == null) return 0;
    int score = 0;

    NutrimentsDto nut = dto.getNutriments();
    if (nut != null) {
        if (nut.hasMeaningfulAnvisaNutrients()) {
            score += 40;
        } else if (nut.hasAnvisaCoreNutrients()) {
            score += 25;
        }
        if (nut.getEnergyKcal100g() != null && nut.getEnergyKcal100g() > 0) {
            score += 10;
        }
    }

    if (dto.hasNutriScore()) {
        score += 20;
    }
    if (dto.hasNovaGroup()) {
        score += 15;
    }
    if (dto.hasPhysicalContext()) {
        score += 10;
    }
    if (dto.getImageUrl() != null && !dto.getImageUrl().trim().isEmpty()) {
        score += 5;
    }

    return score;
}
```

### E. Reescrita de `trySmartSiblingFallback` com Multi-Merge Ordenado
**Depois:**
```java
private void trySmartSiblingFallback(
        String originalBarcode,
        String currentBarcode,
        String fallbackBarcode,
        ProductDto baseProduct,
        ProductCallback callback
) {
    String searchTerm = buildSearchTerm(baseProduct);
    if (searchTerm == null || searchTerm.trim().isEmpty()) {
        deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
        return;
    }

    Call<ProductSearchResponseDto> searchCall = api.searchProducts(
            searchTerm,
            1,
            "process",
            1,
            REQUEST_FIELDS,
            25 // Expandido para 25 para capturar variantes globais completas
    );
    activeCalls.add(searchCall);

    searchCall.enqueue(new Callback<ProductSearchResponseDto>() {
        @Override
        public void onResponse(
                @NonNull Call<ProductSearchResponseDto> call,
                @NonNull Response<ProductSearchResponseDto> response
        ) {
            activeCalls.remove(call);
            if (call.isCanceled()) return;

            if (response.isSuccessful() && response.body() != null && response.body().getProducts() != null) {
                List<ProductDto> siblings = response.body().getProducts();
                List<ProductDto> compatibleSiblings = new java.util.ArrayList<>();

                for (ProductDto sibling : siblings) {
                    if (sibling.getCode() != null && sibling.getCode().equals(baseProduct.getCode())) {
                        continue;
                    }
                    if (isCompatibleSibling(baseProduct, sibling)) {
                        compatibleSiblings.add(sibling);
                    }
                }

                // Ordena os irmãos compatíveis do maior score de completude para o menor
                java.util.Collections.sort(compatibleSiblings, (a, b) ->
                        Integer.compare(scoreProductCompleteness(b), scoreProductCompleteness(a)));

                // Mescla progressivamente dos melhores candidatos até ficar plenamente classificado
                for (ProductDto sibling : compatibleSiblings) {
                    baseProduct.mergeFromSibling(sibling);
                    if (baseProduct.isFullyClassified()) {
                        break;
                    }
                }
            }

            deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
        }

        @Override
        public void onFailure(
                @NonNull Call<ProductSearchResponseDto> call,
                @NonNull Throwable t
        ) {
            activeCalls.remove(call);
            if (call.isCanceled()) return;
            // Se falhou a busca em cascata, ainda entrega o produto base
            deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
        }
    });
}
```

### F. Proteção do Cache L1 (`deliverSuccess`)
**Antes (Linhas 297–305):**
```java
MEMORY_CACHE.put(originalBarcode, produto);
MEMORY_CACHE.put(currentBarcode, produto);
```

**Depois:**
```java
// Só grava no cache se o produto possuir dados nutricionais válidos
// Produtos degradados por falha temporária de rede continuam exigindo nova busca
if (produto.hasDadosNutricionais()) {
    MEMORY_CACHE.put(originalBarcode, produto);
    MEMORY_CACHE.put(currentBarcode, produto);
    if (fallbackBarcode != null) {
        MEMORY_CACHE.put(fallbackBarcode, produto);
    }
}
```

---

## 🧪 3. Plano de Testes Unitários e de Integração

1. **Teste `isCompatibleSiblingRejectsCrossVariant`:**
   - Base: `"Monster Energy Ultra Strawberry Dreams"`.
   - Candidato A: `"Monster Energy Ultra Strawberry Dreams"` $\rightarrow$ `true`.
   - Candidato B: `"Monster Energy Original"` $\rightarrow$ `false` (diverge em `"ultra"` e `"strawberry"`).
   - Candidato C: `"Monster Pipeline Punch"` $\rightarrow$ `false` (diverge em `"pipeline"` e `"punch"`).
2. **Teste `scoreProductCompleteness`:**
   - DTO com Nutri-Score, NOVA 4, tabela completa e foto deve pontuar $\ge 90$.
   - DTO apenas com nome e calorias deve pontuar $\le 20$.
3. **Teste `cacheNotPoisonedOnIncompleteProduct`:**
   - Ao entregar produto com `hasDadosNutricionais() == false`, verificar que `MEMORY_CACHE.get(barcode) == null`.

---

## ✅ 4. Critérios de Aceite
- [ ] A busca em cascata inspeciona até 25 registros do catálogo do OFF.
- [ ] Versões Zero Açúcar e com Açúcar do mesmo fabricante nunca são mescladas entre si.
- [ ] Produtos incompletos não travam o cache L1 da aplicação.
- [ ] Cancelamento de chamadas Retrofit não gera crash por callback órfão.
